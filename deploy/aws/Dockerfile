FROM mysql:8.4

WORKDIR /app

# AWS RDS Mumbai CA certificates
ADD --chmod=0644 https://truststore.pki.rds.amazonaws.com/ap-south-1/ap-south-1-bundle.pem /app/rds-ca.pem

# Database schema
COPY schema.sql /app/schema.sql

# Initialization script
COPY --chmod=0755 init-db.sh /app/init-db.sh

# Run as non-root user
USER mysql

ENTRYPOINT ["/app/init-db.sh"]
