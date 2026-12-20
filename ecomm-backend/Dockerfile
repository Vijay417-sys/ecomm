# Stage 1 - Build Spring Boot application
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .

RUN mvn -B dependency:go-offline

COPY src ./src

RUN mvn -B clean verify


# Stage 2 - Run Spring Boot application
FROM eclipse-temurin:21-jre

WORKDIR /app

# Create a non-root application user
RUN groupadd --gid 10001 spring && \
    useradd --uid 10001 --gid spring \
    --no-create-home spring && \
    mkdir -p /app/uploads && \
    chown -R spring:spring /app

COPY --from=builder --chown=spring:spring \
    /app/target/*.jar /app/app.jar

ENV SERVER_ADDRESS=0.0.0.0
ENV SERVER_PORT=5050
ENV UPLOAD_DIR=/app/uploads

USER spring

EXPOSE 5050

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "-jar", "/app/app.jar"]