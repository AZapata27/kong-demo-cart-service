# kong-demo-cart-service

`cart-service`, el microservicio de carrito de compras. **v2 corre en Quarkus 3.33 LTS con Java 25** y es la
migración de la v1 en Spring Boot 3.5 con Java 21, que queda en la rama `release/v1`. También es el
backend real de la demo de canary release con Kong Konnect.

La idea de la demo es esta: v1 y v2 exponen **el mismo contrato HTTP** (`api/openapi.yaml`),
Kong reparte el tráfico entre las dos, y cada respuesta dice quién contestó con los headers
`X-Service-Version` y `X-Service-Runtime`.

## Stack

| | v1 (`release/v1`) | v2 (`main`) |
|---|---|---|
| Java | 21 | 25 |
| Framework | Spring Boot 3.5.16 | Quarkus 3.33.5.1 (LTS) |
| REST | Spring Web MVC | Quarkus REST (Jakarta REST) |
| Persistencia | Spring Data JPA | Hibernate ORM with Panache |
| Base de datos | PostgreSQL 17 + Flyway | **la misma base**, con las mismas migraciones |
| Contrato | springdoc → `api/openapi.yaml` | SmallRye OpenAPI, con un test de drift contra ese archivo |
| Errores | `ProblemDetail` (RFC 9457) | mapper propio con la misma forma |
| Health | Actuator | SmallRye Health en los mismos paths |

## Reglas de negocio

| Regla | Valor por defecto (`cart.*` en `application.yml`) |
|---|---|
| Máximo de unidades por producto | 10 |
| Máximo de productos distintos | 20 |
| Stock | Se valida al agregar y se descuenta al hacer checkout, todo o nada |
| Cupones | `SAVE10` 10 %, `FLAT5` 5.00 si el subtotal ≥ 50.00, `FREESHIP` envío gratis |
| Envío | 7.99, gratis si (subtotal − descuento) ≥ 100.00 |
| Impuesto | 19 % sobre (subtotal − descuento); el envío no paga impuesto |
| Redondeo | 2 decimales, HALF_EVEN |
| Carrito cerrado | Después del checkout no se puede modificar (`CART_CLOSED`) |
| Concurrencia | Optimistic locking (`@Version`) en carrito y producto → 409 |

## API

| Método | Path | Qué hace |
|---|---|---|
| GET | `/products` | Catálogo con stock |
| POST | `/carts` | Crea un carrito (`201` + `Location`) |
| GET | `/carts/{cartId}` | Carrito con totales |
| POST | `/carts/{cartId}/items` | Agrega un producto (suma unidades si ya estaba) |
| PUT | `/carts/{cartId}/items/{sku}` | Cambia la cantidad |
| DELETE | `/carts/{cartId}/items/{sku}` | Quita el producto |
| PUT / DELETE | `/carts/{cartId}/coupon` | Aplica o quita el cupón |
| POST | `/carts/{cartId}/checkout` | Reserva stock y cierra el carrito |
| GET | `/version` | Servicio, versión y runtime que respondió |
| GET | `/health`, `/health/liveness`, `/health/readiness` | Health checks |
| GET | `/openapi`, `/swagger-ui` | Contrato y UI |

Códigos de error: `CART_NOT_FOUND`, `PRODUCT_NOT_FOUND`, `ITEM_NOT_IN_CART` (404);
`INSUFFICIENT_STOCK`, `QUANTITY_LIMIT_EXCEEDED`, `ITEMS_LIMIT_EXCEEDED`, `INVALID_COUPON`,
`EMPTY_CART`, `CART_CLOSED` (422); `VALIDATION_ERROR` (400); `CONCURRENT_MODIFICATION` (409).

## Correrlo

```bash
docker compose up -d postgres # Postgres en :5432 (bases cart y cart_test)
./mvnw verify                 # 18 tests: dominio, contrato HTTP y drift de OpenAPI (Java 25, usan cart_test)
./mvnw quarkus:dev            # http://localhost:8080/swagger-ui con live reload (usa cart)
```

`http/cart.http` tiene el recorrido completo para el HTTP Client de IntelliJ o el REST
Client de VS Code.

### Correr v1 y v2 juntas

Para la demo del canary no hace falta nada de esto: en `kong-canary-release-demo`,
`.\demo.ps1 preparar` construye las dos imágenes desde este repo y `.\demo.ps1 subir` levanta todo.

A mano, v1 se construye desde la rama **`release/v1`** (no desde el tag `v1.1.0`, que no trae el
agente de OpenTelemetry y no arranca con este compose):

```bash
# 1. Imagen de v1 (una sola vez, o cuando cambie release/v1)
git fetch origin release/v1
git worktree add --detach ../cart-service-v1 origin/release/v1
docker build -t cart-service:1.1.0-spring ../cart-service-v1

# 2. Postgres, v1 en :8081 y v2 en :8082, todos sobre la misma base.
#    Siempre desde ESTA carpeta: el compose de cart-service-v1 usa los mismos nombres de contenedor.
docker compose up --build -d

# 3. Mismo escenario contra las dos + carritos que cruzan de versión; falla si algo difiere
python3 scripts/compare-v1-v2.py
```

La única diferencia que se acepta es el cuerpo de `/health`, porque cada runtime lista sus
checks a su manera. Solo `status` es parte del contrato.

### Imagen nativa

```bash
docker build -f Dockerfile.native -t cart-service:2.0.0-native .
```

Usa Mandrel para JDK 25. Tarda varios minutos en construir, y el CI la construye y la prueba en
cada PR.

## Observabilidad (OpenTelemetry)

v2 usa la extensión **`quarkus-opentelemetry`** (no el Java agent). Exporta por OTLP/HTTP al
collector del repo `kong-canary-release-demo` (perfil `observability`, `:4318` en el host):

- Spans de Quarkus REST, de Hibernate/Agroal y de cada sentencia SQL
  (`quarkus.datasource.jdbc.telemetry=true` + `opentelemetry-jdbc`).
- Logs por OTLP (`quarkus.otel.logs.enabled=true`, propiedad de build) con `trace_id`,
  `span_id` y el MDC, así que `correlation_id` llega a Loki.
- **Propagación W3C**: lee el `traceparent` que inyecta Kong; los spans de v2 quedan como
  hijos de `kong.balancer` en la misma traza.
- `CorrelationIdFilter` hace lo mismo que en v1: `X-Request-ID` (plugin correlation-id de
  Kong) al MDC y como atributo `correlation_id` del span, más
  `http.request.header.x-request-id` / `x-user-id` para que las consultas sirvan igual en v1 y v2.
- Mismo `service.name` (`cart-service`) que v1; `service.version` (2.0.0) las distingue.
- Muestreo `parentbased_always_off`: solo se traza lo que Kong trazó (los health checks no).
  `OTEL_TRACES_SAMPLER=parentbased_always_on` para trazar llamadas directas a :8082.
- Funciona igual en la imagen nativa: la extensión se compila dentro del binario.
  `OTEL_SDK_DISABLED=true` apaga la telemetría sin recompilar.

Por qué no el agente en v2: el agente instrumenta bytecode al cargar clases en la JVM y un
binario nativo no tiene ese momento, así que con Mandrel no aplica. En modo JVM sí cargaría,
pero Quarkus ya instrumenta sus extensiones y la guía oficial no lo recomienda: se duplicarían
spans y sumaría arranque y memoria, justo lo que la migración quiere mostrar.

### Cómo lo hace la v1 (Spring Boot, en `main` antes de la migración)

v1 se instrumenta con el **OpenTelemetry Java agent 2.34.0**, que viene dentro de la imagen
(`/otel/opentelemetry-javaagent.jar`, verificado por checksum) y se activa con
`JAVA_TOOL_OPTIONS` en `docker-compose.yml`. Sin cambiar código, el agente crea spans de la
request HTTP, de JPA/Hibernate y de cada consulta JDBC, y envía los logs de Logback por OTLP.

```
cliente -> Kong (span kong.balancer) --traceparent--> cart-v1 (POST /carts -> JPA -> INSERT)
                       \                                   \
                        +-------- OTLP/HTTP :4318 ----------+--> OTel Collector -> Tempo / Loki
```

- **Propagación W3C**: Kong manda el header `traceparent` con el trace id; el agente lo lee y
  los spans de cart-service quedan como hijos de `kong.balancer` en la MISMA traza.
- **Correlation id**: el plugin correlation-id de Kong manda `X-Request-ID`.
  `CorrelationIdFilter` lo pone en el MDC (`correlation_id`) y como atributo del span; el
  agente además guarda `http.request.header.x-request-id` y `x-user-id`.
- **Logs ↔ trazas**: cada log lleva `trace_id`, `span_id` y `correlation_id` (consola y Loki).
- **Muestreo**: `parentbased_always_off`, solo se traza lo que Kong trazó. Los health checks
  de Kong no generan trazas. Para trazar un `curl` directo a :8081:
  `$env:OTEL_TRACES_SAMPLER="parentbased_always_on"; docker compose up -d --force-recreate cart-v1`.
- El collector vive en el repo `kong-canary-release-demo` (perfil `observability`) y publica
  `:4318` en el host; el contenedor llega por `host.docker.internal`. Sin el collector el
  servicio funciona igual (el agente solo registra que no pudo exportar). `OTEL_ENABLED=false`
  apaga el agente.

## Estructura

```
domain/        Entidades JPA (Cart, CartItem, Product), reglas, cupones y PricingPolicy.
               Sin dependencias del framework: pasó de v1 a v2 sin cambios.
persistence/   Repositorios Panache (en v1 eran Spring Data y vivían en domain/).
application/   CartService: casos de uso y transacciones.
api/           Recursos REST, DTOs de request, problem details y exception mappers.
config/        @ConfigMapping, productores CDI y header de versión.
```

## Qué cambió en la migración

| Spring Boot (v1) | Quarkus (v2) |
|---|---|
| `@RestController`, `@GetMapping`… | `@Path`, `@GET`… (Quarkus REST) |
| `@Service` + `@Transactional` de Spring | `@ApplicationScoped` + `jakarta.transaction.Transactional` |
| `JpaRepository`, `findAllByOrderBySkuAsc()` | `PanacheRepositoryBase`, `listAll(Sort.by("sku"))` |
| `@ConfigurationProperties` (records) | `@ConfigMapping` (interfaces) |
| `@Configuration` + `@Bean` | `@Produces @Singleton` (CDI) |
| `@RestControllerAdvice` + `ProblemDetail` | `@ServerExceptionMapper` + record `Problem` |
| `OncePerRequestFilter` | `@ServerResponseFilter` |
| Actuator en `/health` | `quarkus.smallrye-health.root-path=/health` |
| `@SpringBootTest` + MockMvc | `@QuarkusTest` + RestAssured, con los mismos escenarios |

No cambiaron las entidades JPA, las reglas, `PricingPolicy`, las migraciones de Flyway, los
tests de dominio ni el contrato.

**Trampa encontrada:** con `@Consumes(JSON)` a nivel de clase, un `POST /checkout` sin body
ni `Content-Type` devuelve 415 en Quarkus, mientras que Spring lo acepta. Por eso
`@Consumes` va solo en los métodos que reciben body. Los tests de contrato lo detectaron.

## Línea base para comparar

Medido en el sandbox de desarrollo, con las dos en JVM, sin tuning y arrancando al mismo tiempo
en el mismo host. Es solo una referencia: hay que repetir la medición en una máquina dedicada.

| Métrica | v1 Spring Boot 3.5 / Java 21 | v2 Quarkus 3.33 / Java 25 (JVM) |
|---|---|---|
| Arranque | ~4.8–5.2 s | ~3.2 s |
| RSS después de arrancar | ~370 MB | ~225 MB |

## Flujo de trabajo (GitHub flow)

1. `main` siempre se puede desplegar. Nadie hace commit directo a `main`.
2. Cada cambio va en una rama corta (`feature/…`, `fix/…`) que sale de `main`.
3. Se abre un PR. El CI corre los tests, la imagen JVM y la imagen nativa.
4. Se hace merge con squash cuando el CI está en verde, y la rama se borra.
5. Las versiones se marcan con tags (`v1.0.0` con H2, `v1.1.0` con Postgres, `v2.0.0`).

## Base de datos compartida

v1 y v2 usan **la misma base Postgres**, como dos versiones de un servicio durante un
canary. Esto implica tres cosas:

- **Las migraciones las aplica quien arranque primero.** Flyway usa un lock de Postgres y
  las dos versiones leen la misma tabla `flyway_schema_history`. Toda migración nueva tiene
  que ser compatible con la versión anterior (expand/contract), porque las dos conviven
  sobre el mismo esquema.
- **El estado es uno solo.** Un carrito creado en v1 se puede leer y cerrar en v2, y al
  revés. `scripts/compare-v1-v2.py` lo comprueba en las dos direcciones.
- **La concurrencia se resuelve en la base.** Si dos checkouts compiten por el mismo stock
  desde versiones distintas, el `@Version` (optimistic locking) deja pasar uno y el otro
  recibe `409 CONCURRENT_MODIFICATION`. El stock nunca queda negativo.
