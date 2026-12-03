#!/bin/sh
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
    -v household_password="$HOUSEHOLD_DB_PASSWORD" \
    -v inventory_password="$INVENTORY_DB_PASSWORD" \
    -v shopping_password="$SHOPPING_DB_PASSWORD" <<'SQL'
CREATE ROLE household LOGIN PASSWORD :'household_password';
CREATE ROLE inventory LOGIN PASSWORD :'inventory_password';
CREATE ROLE shopping LOGIN PASSWORD :'shopping_password';
CREATE DATABASE pantryflow_household OWNER household;
CREATE DATABASE pantryflow_inventory OWNER inventory;
CREATE DATABASE pantryflow_shopping OWNER shopping;
REVOKE CONNECT ON DATABASE pantryflow_household FROM PUBLIC;
REVOKE CONNECT ON DATABASE pantryflow_inventory FROM PUBLIC;
REVOKE CONNECT ON DATABASE pantryflow_shopping FROM PUBLIC;
SQL
