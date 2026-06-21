# syntax=docker/dockerfile:1

# ---- Build stage: compile + package the executable Spring Boot jar ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Warm the Gradle/dependency cache on its own layer (only re-runs when build files change).
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null 2>&1 || true

# Build (tests run in CI / Phase 6, not in the image build).
COPY src ./src
RUN ./gradlew --no-daemon clean bootJar -x test

# ---- Runtime stage: slim JRE ----
FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

# Run as a non-root user; pre-own the uploads dir so the mounted volume inherits
# 1001 ownership (otherwise local file storage can't write to a root-owned volume).
RUN useradd -r -u 1001 spring \
    && mkdir -p /data/uploads \
    && chown -R spring /data/uploads
USER spring

COPY --from=build /app/build/libs/*.jar app.jar

EXPOSE 8080
ENV JAVA_OPTS=""

# TCP liveness check (no curl/wget dependency in the JRE image).
HEALTHCHECK --interval=15s --timeout=3s --start-period=40s --retries=5 \
  CMD bash -c ':> /dev/tcp/127.0.0.1/8080' || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
