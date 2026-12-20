#!/usr/bin/env bash

set -euo pipefail

echo "Starting Everyday Finds database initialization"

: "${DB_HOST:?DB_HOST is required}"
: "${DB_ADMIN_USER:?DB_ADMIN_USER is required}"
: "${DB_ADMIN_PASSWORD:?DB_ADMIN_PASSWORD is required}"
: "${DB_USER:?DB_USER is required}"
: "${DB_PASSWORD:?DB_PASSWORD is required}"

DB_NAME="ecommerce_db"
DB_PORT="3306"

if [[ "$DB_USER" != "ecommerce_app" ]]; then
    echo "Unexpected application username"
    exit 1
fi

if [[ ! "$DB_PASSWORD" =~ ^[a-f0-9]{48}$ ]]; then
    echo "Unexpected application password format"
    exit 1
fi

mysql_admin() {
    MYSQL_PWD="$DB_ADMIN_PASSWORD" mysql \
        --host="$DB_HOST" \
        --port="$DB_PORT" \
        --user="$DB_ADMIN_USER" \
        --ssl-mode=VERIFY_IDENTITY \
        --ssl-ca=/app/rds-ca.pem \
        --connect-timeout=15 \
        --database="$DB_NAME" \
        "$@"
}

echo "Checking database connection"

mysql_admin -e "SELECT 1;"

echo "Checking existing tables"

TABLE_COUNT=$(mysql_admin -Nse \
    "SELECT COUNT(*) FROM information_schema.tables
     WHERE table_schema='ecommerce_db';")

if [[ "$TABLE_COUNT" != "0" ]]; then
    echo "Database already contains tables. Initialization stopped."
    exit 1
fi

echo "Importing database schema"

mysql_admin < /app/schema.sql

TABLE_COUNT=$(mysql_admin -Nse \
    "SELECT COUNT(*) FROM information_schema.tables
     WHERE table_schema='ecommerce_db';")

if [[ "$TABLE_COUNT" != "21" ]]; then
    echo "Schema verification failed"
    exit 1
fi

echo "Successfully imported 21 tables"

echo "Creating application database user"

mysql_admin <<SQL
CREATE USER 'ecommerce_app'@'%'
IDENTIFIED BY '${DB_PASSWORD}'
REQUIRE SSL;

GRANT SELECT, INSERT, UPDATE, DELETE
ON ecommerce_db.*
TO 'ecommerce_app'@'%';
SQL

echo "Verifying application database access"

MYSQL_PWD="$DB_PASSWORD" mysql \
    --host="$DB_HOST" \
    --port="$DB_PORT" \
    --user="$DB_USER" \
    --ssl-mode=VERIFY_IDENTITY \
    --ssl-ca=/app/rds-ca.pem \
    --connect-timeout=15 \
    --database="$DB_NAME" \
    -e "SELECT COUNT(*) AS total_products FROM products;"

echo "Database initialization completed successfully"
