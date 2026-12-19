# syntax=docker/dockerfile:1
# v2 (Quarkus, JVM mode). For a native image see Dockerfile.native.

# ---- build ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY api api
COPY src src
RUN ./mvnw -B -q package -DskipTests

# ---- runtime ----
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
# fast-jar layout: dependencies first so they stay cached between builds
COPY --from=build --chown=10001 /workspace/target/quarkus-app/lib/ lib/
COPY --from=build --chown=10001 /workspace/target/quarkus-app/*.jar ./
COPY --from=build --chown=10001 /workspace/target/quarkus-app/app/ app/
COPY --from=build --chown=10001 /workspace/target/quarkus-app/quarkus/ quarkus/
USER 10001
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=10s --timeout=3s --start-period=20s --retries=5 \
  CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /health/readiness HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q '\"UP\"' <&3"]
ENTRYPOINT ["java", "-jar", "/app/quarkus-run.jar"]
