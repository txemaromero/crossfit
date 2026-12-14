# syntax=docker/dockerfile:1

# ---- Build: compiles the fat jar (tests run in CI, not here) -------------------------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
    && cp target/user-service-*.jar /workspace/app.jar

# ---- Runtime: JRE only, non-root user --------------------------------------------------------------------------
FROM eclipse-temurin:17-jre
RUN (command -v curl > /dev/null || (apt-get update \
        && apt-get install -y --no-install-recommends curl \
        && rm -rf /var/lib/apt/lists/*)) \
    && groupadd --system wodtracker \
    && useradd --system --gid wodtracker --no-create-home --shell /usr/sbin/nologin wodtracker
WORKDIR /app
COPY --from=build --chown=wodtracker:wodtracker /workspace/app.jar app.jar
USER wodtracker

ENV SERVER_PORT=8081 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8081
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS "http://localhost:${SERVER_PORT}/actuator/health" || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
