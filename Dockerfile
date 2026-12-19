# syntax=docker/dockerfile:1

# ---- build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

# ---- runtime ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /workspace/target/cart-service.jar app.jar
# OpenTelemetry Java agent (traces + logs, no code changes). It is only loaded when
# JAVA_TOOL_OPTIONS has -javaagent:/otel/opentelemetry-javaagent.jar (see docker-compose.yml).
# Version pinned and verified by checksum: Maven Central publishes the .sha256 next to the jar.
ARG OTEL_AGENT_VERSION=2.34.0
ADD --chmod=0444 --checksum=sha256:da44154cea128257779c8a782b9651fd7c0c6aa177cd3810f9a867ac8509555d \
    https://repo1.maven.org/maven2/io/opentelemetry/javaagent/opentelemetry-javaagent/${OTEL_AGENT_VERSION}/opentelemetry-javaagent-${OTEL_AGENT_VERSION}.jar \
    /otel/opentelemetry-javaagent.jar
# ADD --chmod también aplica 0444 a la carpeta /otel que crea: sin el bit x el usuario no root
# no llega al jar y la JVM falla con "Error opening zip file".
RUN chmod 0755 /otel
USER 10001
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=5 \
  CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /health/readiness HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q '\"UP\"' <&3"]
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
