#!/bin/bash
# Development and tests only: gives all database users the same password. In production an administrator sets them.
set -e
for user in reporter_owner reporter_app reporter_ai reporter_ai_basic shop_app; do
    psql -v ON_ERROR_STOP=1 -q -U "$POSTGRES_USER" -v password="$REPORTER_DB_PASSWORD" <<< "ALTER ROLE $user PASSWORD :'password';"
done
