#!/bin/sh
set -eu
umask 077
# A follower (docker-compose.replica.yml) gets the role from its primary and accepts no changes.
if [ "$(psql -X -Atc 'SELECT pg_is_in_recovery()')" = t ] && [ -s /credentials/password ]; then
    exit 0
fi
psql -X -v ON_ERROR_STOP=1 -f /setup/monitoring-role.sql
if [ ! -s /credentials/password ]; then
    head -c 32 /dev/urandom | base64 | tr -d '\n' > /credentials/password
fi
# psql encrypts the password before sending the role change to PostgreSQL.
pw=$(cat /credentials/password)
printf '%s\n%s\n' "$pw" "$pw" | psql -X -v ON_ERROR_STOP=1 -c '\password wallet_metrics'
chown 65534:65534 /credentials/password
chmod 400 /credentials/password
