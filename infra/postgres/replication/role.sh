#!/bin/sh
# The role that reads the log, on whichever server is the primary.
set -eu
for host in postgres postgres-replica; do
    if [ "$(psql -h "$host" -U wallet -d wallet -Atc 'SELECT pg_is_in_recovery()' 2> /dev/null)" = f ]; then
        psql -h "$host" -U wallet -d wallet -v ON_ERROR_STOP=1 -v password="$REPLICATION_PASSWORD" <<'EOF'
SELECT 'CREATE ROLE replicator LOGIN REPLICATION' WHERE to_regrole('replicator') IS NULL \gexec
ALTER ROLE replicator PASSWORD :'password';
EOF
        exit 0
    fi
done
echo "No primary found"
exit 1
