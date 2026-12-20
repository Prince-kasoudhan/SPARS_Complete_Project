# ==============================================================================
# SPARS Backend - Multi-Stage Production Dockerfile (Java 21 / Spring Boot 3)
# ==============================================================================

# ------------------------------------------------------------------------------
# Stage 1: Build Application with Maven & Eclipse Temurin JDK 21
# ------------------------------------------------------------------------------
FROM maven:3.9.9-eclipse-temurin-21-jammy AS builder
WORKDIR /build

# Pre-cache Maven dependencies layer
COPY pom.xml .
RUN mvn dependency:go-offline -B || true

# Copy source tree and compile executable production artifact
COPY src ./src
RUN mvn clean package -DskipTests -B

# ------------------------------------------------------------------------------
# Stage 2: Minimal & Secure Production Runtime with Eclipse Temurin JRE 21
# ------------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# Install curl for reliable container health checks and clean up apt cache
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/*

# Run as non-privileged service account for container security hardening
RUN groupadd -g 10001 spars && \
    useradd -u 10001 -g spars -m -s /bin/bash spars && \
    mkdir -p /app/uploads/certificates /app/uploads/avatars && \
    chown -R spars:spars /app

# Copy compiled JAR artifact from builder stage
COPY --from=builder --chown=spars:spars /build/target/spars-backend-*.jar /app/spars-backend.jar

USER spars:spars

# Production profile and environment defaults
ENV SPRING_PROFILES_ACTIVE=prod
ENV SPARS_RELEASE=true
ENV SERVER_PORT=8080

EXPOSE 8080

# Production Health Check probe against Spring Boot health endpoint
HEALTHCHECK --interval=20s --timeout=5s --start-period=35s --retries=3 \
  CMD curl -f http://localhost:8080/api/health || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/spars-backend.jar"]
