# Build stage
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /app

# Copy parent pom
COPY pom.xml .
COPY shared/common/pom.xml shared/common/
COPY shared/common/src shared/common/src

# Copy service pom
COPY resume-service/pom.xml resume-service/
COPY resume-service/src resume-service/src

# Build the project
RUN apk add --no-cache curl
RUN --mount=type=cache,target=/root/.m2 \
    cd shared/common && mvn clean install -DskipTests && \
    cd ../.. && \
    cd resume-service && mvn clean package -DskipTests

# Run stage
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN apk add --no-cache curl

# Copy jar from builder
COPY --from=builder /app/resume-service/target/*.jar app.jar

EXPOSE 8082

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:8082/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
