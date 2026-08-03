# =======================================================================
# VaultX Backend — Multi-Stage Dockerfile
# Stage 1: Build JAR with Maven
# Stage 2: Run with minimal JRE image
# =======================================================================

# ---- Stage 1: Build ----
FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy Maven descriptor first for dependency caching
COPY pom.xml .
RUN mvn dependency:go-offline -q

# Copy source code and build
COPY src ./src
RUN mvn clean package -DskipTests -q

# ---- Stage 2: Runtime ----
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Non-root user for security
RUN addgroup -S vaultx && adduser -S vaultx -G vaultx
USER vaultx

# Copy built artifact
COPY --from=builder /app/target/vaultx-backend-1.0.0.jar app.jar

# Expose API port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

# Start application
ENTRYPOINT ["java", "-jar", "app.jar"]
