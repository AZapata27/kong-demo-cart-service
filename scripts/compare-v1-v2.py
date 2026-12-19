#!/usr/bin/env python3
"""
Runs the same scenario against v1 and v2 and diffs status codes, content types and JSON
bodies. Generated values (ids, timestamps, Location, runtime/version) are normalised.
Both versions share one Postgres, so it also checks that a cart created in one version
can be used from the other.

Usage: python3 scripts/compare-v1-v2.py [V1_URL] [V2_URL]
Default: http://localhost:8081 and http://localhost:8082 (docker compose ports).
"""
import json
import re
import sys
import urllib.error
import urllib.request

V1 = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8081"
V2 = sys.argv[2] if len(sys.argv) > 2 else "http://localhost:8082"
UUID = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
VOLATILE = {"createdAt", "updatedAt", "runtime", "version", "javaVersion"}


def call(base, method, path, body=None, content_type=True):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(base + path, data=data, method=method)
    if data is not None and content_type:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req) as r:
            status, headers, raw = r.status, r.headers, r.read()
    except urllib.error.HTTPError as e:
        status, headers, raw = e.code, e.headers, e.read()
    ctype = (headers.get("Content-Type") or "").split(";")[0]
    try:
        payload = json.loads(raw) if raw else None
    except ValueError:
        payload = raw.decode(errors="replace")
    return status, ctype, payload


def normalise(value):
    if isinstance(value, dict):
        return {k: ("<volatile>" if k in VOLATILE else normalise(v)) for k, v in sorted(value.items())}
    if isinstance(value, list):
        return [normalise(v) for v in value]
    if isinstance(value, str):
        return UUID.sub("<uuid>", value)
    if isinstance(value, float) and value.is_integer():
        return value  # 0.0 vs 0 would still differ; both runtimes write 0.00 as 0.0
    return value


def scenario(base):
    out = []
    def step(name, method, path, body=None, **kw):
        status, ctype, payload = call(base, method, path, body, **kw)
        out.append((name, status, ctype, normalise(payload)))
        return payload
    step("version", "GET", "/version")
    status, _, payload = call(base, "GET", "/health/readiness")
    out.append(("health (status only)", status, "-", {"status": payload.get("status")}))
    cart = step("create cart", "POST", "/carts", {"customerId": "diff"})
    cid = cart["id"]
    step("add KB-001", "POST", f"/carts/{cid}/items", {"sku": "KB-001", "quantity": 1})
    step("add MS-002", "POST", f"/carts/{cid}/items", {"sku": "MS-002", "quantity": 2})
    step("change qty", "PUT", f"/carts/{cid}/items/MS-002", {"quantity": 1})
    step("coupon SAVE10", "PUT", f"/carts/{cid}/coupon", {"code": "save10"})
    step("bad coupon", "PUT", f"/carts/{cid}/coupon", {"code": "NOPE"})
    step("remove coupon", "DELETE", f"/carts/{cid}/coupon")
    step("too many units", "POST", f"/carts/{cid}/items", {"sku": "KB-001", "quantity": 10})
    step("no stock", "POST", f"/carts/{cid}/items", {"sku": "ST-006", "quantity": 4})
    step("unknown product", "POST", f"/carts/{cid}/items", {"sku": "XX-999", "quantity": 1})
    step("remove missing item", "DELETE", f"/carts/{cid}/items/CB-004")
    step("validation", "POST", f"/carts/{cid}/items", {"sku": "", "quantity": 0})
    step("get cart", "GET", f"/carts/{cid}")
    step("checkout (no body)", "POST", f"/carts/{cid}/checkout")
    step("closed cart", "POST", f"/carts/{cid}/items", {"sku": "KB-001", "quantity": 1})
    empty = step("create empty", "POST", "/carts", {"customerId": "diff-2"})
    step("checkout empty", "POST", f"/carts/{empty['id']}/checkout")
    step("unknown cart", "GET", "/carts/00000000-0000-0000-0000-000000000000")
    return out


def cross_version():
    """A cart opened in v1 and finished in v2 (and the other way round)."""
    ok = True
    for first, second in ((V1, V2), (V2, V1)):
        _, _, cart = call(first, "POST", "/carts", {"customerId": "cross"})
        call(first, "POST", f"/carts/{cart['id']}/items", {"sku": "CB-004", "quantity": 2})
        s1, _, read = call(second, "GET", f"/carts/{cart['id']}")
        s2, _, done = call(second, "POST", f"/carts/{cart['id']}/checkout")
        s3, _, closed = call(first, "POST", f"/carts/{cart['id']}/items", {"sku": "CB-004", "quantity": 1})
        good = (s1 == 200 and read["items"][0]["quantity"] == 2 and s2 == 200
                and done["status"] == "CHECKED_OUT" and s3 == 422 and closed["code"] == "CART_CLOSED")
        label = "v1 -> v2" if first == V1 else "v2 -> v1"
        print(f"{'OK  ' if good else 'FAIL'} cross-version {label}: create+add in one, read+checkout in the other,"
              f" then the first sees it closed ({s1}, {s2}, {s3})")
        ok = ok and good
    return ok


def main():
    # Catalog first, before any checkout changes the shared stock.
    p1, p2 = call(V1, "GET", "/products"), call(V2, "GET", "/products")
    print(f"{'OK  ' if p1 == p2 else 'DIFF'} products               v1={p1[0]} v2={p2[0]}")
    a, b = scenario(V1), scenario(V2)
    diffs = 0 if p1 == p2 else 1
    for (name, s1, c1, p1), (_, s2, c2, p2) in zip(a, b):
        same = (s1, c1, p1) == (s2, c2, p2)
        print(f"{'OK  ' if same else 'DIFF'} {name:22} v1={s1} {c1:26} v2={s2} {c2}")
        if not same:
            diffs += 1
            print("     v1:", json.dumps(p1, sort_keys=True))
            print("     v2:", json.dumps(p2, sort_keys=True))
    print(f"\n{len(a) + 1 - diffs}/{len(a) + 1} steps identical\n")
    shared = cross_version()
    sys.exit(1 if diffs or not shared else 0)


if __name__ == "__main__":
    main()
