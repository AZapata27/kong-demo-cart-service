# cart-service

Microservicio de carrito de compras (v1, Spring Boot). Es la línea base de una migración
a Quarkus (v2) y el backend real de la PoC de canary release con Kong Konnect.

La idea de la demo: v1 y v2 exponen **el mismo contrato HTTP** (`api/openapi.yaml`), Kong
reparte el tráfico entre las dos, y cada respuesta dice quién contestó con los headers
`X-Service-Version` y `X-Service-Runtime`.

## Stack (v1)

| | |
|---|---|
| Java | 21 |
| Framework | Spring Boot 3.5.16 (Web MVC, Data JPA, Validation, Actuator) |
| Base de datos | PostgreSQL 17 + Flyway (el esquema y el catálogo se crean al arrancar) |
| Contrato | OpenAPI 3.1 generado por springdoc, versionado en `api/openapi.yaml` |
| Errores | RFC 9457 `application/problem+json` con un `code` estable |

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
./mvnw verify                 # 17 tests: dominio + contrato HTTP (usan cart_test)
./mvnw spring-boot:run        # http://localhost:8080/swagger-ui (usa cart)

docker compose up --build     # Postgres + v1 en http://localhost:8081
```

La base es **compartida**: cuando exista v2, correrá contra la misma base. Así un carrito
creado en una versión se puede leer y cerrar en la otra, como pasa en un canary real. Las
migraciones de Flyway deben ser compatibles hacia atrás (expand/contract), porque las dos
versiones conviven sobre el mismo esquema. La conexión se configura con `DB_URL`, `DB_USER` y
`DB_PASSWORD`.

`http/cart.http` tiene el recorrido completo para IntelliJ o VS Code (REST Client).

## Observabilidad (OpenTelemetry)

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
- El collector vive en el repo `kong-poc-canary-konnect` (perfil `observability`) y publica
  `:4318` en el host; el contenedor llega por `host.docker.internal`. Sin el collector el
  servicio funciona igual (el agente solo registra que no pudo exportar). `OTEL_ENABLED=false`
  apaga el agente.

## Estructura

```
domain/        Entidades JPA (Cart, CartItem, Product), reglas, cupones y PricingPolicy.
               Sin anotaciones de Spring, salvo los repositorios Spring Data.
application/   CartService: casos de uso y transacciones.
api/           Controllers REST, DTOs de request y manejo de errores.
config/        Propiedades tipadas, wiring del dominio y header de versión.
```

El dominio usa solo `jakarta.persistence`, así que pasa a Quarkus casi sin cambios. Lo que
cambia está en los bordes, y eso es lo que muestra la migración.

## Mapa de migración a Quarkus (v2)

| Spring Boot (v1) | Quarkus (v2) |
|---|---|
| `@RestController`, `@GetMapping`… | Quarkus REST (JAX-RS): `@Path`, `@GET`… |
| `@Service` + `@Transactional` (Spring) | `@ApplicationScoped` + `jakarta.transaction.Transactional` |
| `JpaRepository` | Hibernate ORM with Panache (`PanacheRepositoryBase`) |
| `@ConfigurationProperties` (records) | `@ConfigMapping` |
| `@Configuration` + `@Bean` | CDI `@Produces` |
| `@RestControllerAdvice` + `ProblemDetail` | `ExceptionMapper` (o `quarkus-http-problem`) |
| `OncePerRequestFilter` | `@ServerResponseFilter` / `ContainerResponseFilter` |
| Actuator `/health` | SmallRye Health con `quarkus.smallrye-health.root-path=/health` |
| springdoc | SmallRye OpenAPI |
| Flyway + PostgreSQL | `quarkus-flyway`, `quarkus-flyway-postgresql` y `quarkus-jdbc-postgresql` |
| `@SpringBootTest` + MockMvc | `@QuarkusTest` + RestAssured |

Criterio de éxito de v2: mismo `api/openapi.yaml`, los mismos escenarios de
`CartApiTest` en verde y `X-Service-Runtime: quarkus/…`.

## Línea base para comparar

Medido en el sandbox de desarrollo (JVM 21, sin tuning), solo como referencia. Hay que
repetir la medición en la misma máquina contra v2 (JVM y nativo):

| Métrica | v1 Spring Boot (JVM) |
|---|---|
| Arranque (`Started … in`) | ~4.1 s (con H2) |
| RSS después de arrancar | ~365 MB |
