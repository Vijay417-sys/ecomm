# Stage 1 - Build Spring Boot application
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .

RUN mvn -B dependency:go-offline

COPY src ./src

RUN mvn -B clean verify


# Stage 2 - Prepare AWS RDS truststore
FROM maven:3.9-eclipse-temurin-21 AS certificates

WORKDIR /certs

ADD --chmod=0644 https://truststore.pki.rds.amazonaws.com/ap-south-1/ap-south-1-bundle.pem /certs/rds-bundle.pem

RUN set -eu; \
    awk '/BEGIN CERTIFICATE/{n++} n>0 {print > ("cert-" n ".pem")}' \
    rds-bundle.pem; \
    for cert in cert-*.pem; do \
    if keytool -printcert -file "$cert" | \
    grep -Fq "CN=Amazon RDS ap-south-1 Root CA RSA2048 G1"; then \
    keytool -importcert \
    -noprompt \
    -alias aws-rds-mumbai-rsa2048 \
    -file "$cert" \
    -keystore /certs/rds-truststore.p12 \
    -storetype PKCS12 \
    -storepass changeit; \
    fi; \
    done; \
    keytool -list \
    -keystore /certs/rds-truststore.p12 \
    -storetype PKCS12 \
    -storepass changeit \
    -alias aws-rds-mumbai-rsa2048


# Stage 3 - Run Spring Boot application
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd --gid 10001 spring && \
    useradd --uid 10001 --gid spring \
    --no-create-home spring && \
    mkdir -p /app/uploads && \
    chown -R spring:spring /app

COPY --from=builder --chown=spring:spring \
    /app/target/*.jar /app/app.jar

COPY --from=certificates --chmod=0444 \
    /certs/rds-truststore.p12 /app/rds-truststore.p12

ENV SERVER_ADDRESS=0.0.0.0
ENV SERVER_PORT=5050
ENV UPLOAD_DIR=/app/uploads

USER spring

EXPOSE 5050

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "-jar", "/app/app.jar"]