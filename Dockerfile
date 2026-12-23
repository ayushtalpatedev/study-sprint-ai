# syntax=docker/dockerfile:1
# Multi-stage production Dockerfile for Render (Java 21 + Spring Boot)
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -T 4 dependency:resolve dependency:resolve-plugins

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B clean package -DskipTests

# ---------- runtime ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=build --chown=appuser:appgroup /app/target/*.jar app.jar

USER appuser

ENV SPRING_PROFILES_ACTIVE=prod \
    SERVER_PORT=8080
EXPOSE 8080

# HEALTHCHECK काढलं — Render स्वतःचं /actuator/health वापरतो (dashboard मध्ये सेट करा)

ENTRYPOINT ["sh", "-c", "exec java -XX:MaxRAMPercentage=75.0 \
  -Dserver.port=${PORT:-${SERVER_PORT:-8080}} \
  -Dserver.address=0.0.0.0 \
  -jar /app/app.jar"]