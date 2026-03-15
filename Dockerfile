# ─────────────────────────────────────────────────────────────
# Stage 1: Build
# ─────────────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /build

# Copy only the pom first to cache dependency downloads separately
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source and build the fat JAR, skipping tests
COPY src ./src
RUN mvn package -DskipTests -B

# ─────────────────────────────────────────────────────────────
# Stage 2: Runtime
# ─────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-jammy AS runtime

# Create a non-root user for security hardening
RUN groupadd --gid 1001 appgroup \
 && useradd  --uid 1001 --gid appgroup --no-create-home appuser

WORKDIR /app

# Copy only the fat JAR from the build stage
COPY --from=builder /build/target/template-*.jar app.jar

# Allow the app to write log files inside /app/logs
RUN mkdir -p /app/logs && chown -R appuser:appgroup /app

USER appuser

# Expose the embedded Tomcat port (overridable via SERVER_PORT env var)
EXPOSE 8080

# JVM tuning for containerised environments:
#   - UseContainerSupport: honour cgroup CPU/memory limits
#   - MaxRAMPercentage:    cap heap at 70 % of available container memory
#   - ExitOnOutOfMemoryError: let the orchestrator restart on OOM
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=70.0", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
