#!/usr/bin/env python3
"""
Runs the same scenario against v1 and v2 and diffs status codes, content types and JSON
bodies. Generated values (ids, timestamps, Location, runtime/version) are normalised.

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
    step("products", "GET", "/products")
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


def main():
    a, b = scenario(V1), scenario(V2)
    diffs = 0
    for (name, s1, c1, p1), (_, s2, c2, p2) in zip(a, b):
        same = (s1, c1, p1) == (s2, c2, p2)
        print(f"{'OK  ' if same else 'DIFF'} {name:22} v1={s1} {c1:26} v2={s2} {c2}")
        if not same:
            diffs += 1
            print("     v1:", json.dumps(p1, sort_keys=True))
            print("     v2:", json.dumps(p2, sort_keys=True))
    print(f"\n{len(a) - diffs}/{len(a)} steps identical")
    sys.exit(1 if diffs else 0)


if __name__ == "__main__":
    main()
