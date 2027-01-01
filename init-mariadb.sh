#!/bin/bash
set -euo pipefail

echo "Initializing AXORA databases..."

: "${MARIADB_ROOT_PASSWORD:?Missing MARIADB_ROOT_PASSWORD}"
: "${AUTH_DB_PASSWORD:?Missing AUTH_DB_PASSWORD}"
: "${GESTION_DB_PASSWORD:?Missing GESTION_DB_PASSWORD}"

escape_sql() {
    local value="$1"
    value="${value//\\/\\\\}"
    value="${value//\'/\'\'}"
    printf '%s' "$value"
}

AUTH_PASSWORD="$(escape_sql "$AUTH_DB_PASSWORD")"
GESTION_PASSWORD="$(escape_sql "$GESTION_DB_PASSWORD")"

mariadb -uroot -p"${MARIADB_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS auth_db
CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'auth_user'@'%'
IDENTIFIED BY '${AUTH_PASSWORD}';

ALTER USER 'auth_user'@'%' IDENTIFIED BY '${AUTH_PASSWORD}';

GRANT ALL PRIVILEGES ON auth_db.* TO 'auth_user'@'%';

CREATE DATABASE IF NOT EXISTS gestion_db
CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'gestion_user'@'%'
IDENTIFIED BY '${GESTION_PASSWORD}';

ALTER USER 'gestion_user'@'%' IDENTIFIED BY '${GESTION_PASSWORD}';

GRANT ALL PRIVILEGES ON gestion_db.* TO 'gestion_user'@'%';

FLUSH PRIVILEGES;
SQL

echo "AXORA database initialization completed!"
