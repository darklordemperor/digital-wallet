#!/bin/sh
# Before the backend starts: from this moment on PostgreSQL keeps the log for Debezium, so no event can be missed.
set -eu
psql -v ON_ERROR_STOP=1 -v password="$CDC_PASSWORD" <<'EOF'
SELECT 'CREATE ROLE wallet_cdc LOGIN REPLICATION' WHERE to_regrole('wallet_cdc') IS NULL \gexec
ALTER ROLE wallet_cdc PASSWORD :'password';
SELECT pg_create_logical_replication_slot('wallet_outbox', 'pgoutput')
WHERE NOT EXISTS (SELECT FROM pg_replication_slots WHERE slot_name = 'wallet_outbox');
EOF
