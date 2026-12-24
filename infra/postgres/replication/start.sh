#!/bin/sh
# Starts one of the two PostgreSQL servers of docker-compose.replica.yml. Both run this; which of them is the primary
# is a property of the data, not of the server. PEER is the other one.
#   no data, PEER is a primary       copy it and follow it
#   no data, no PEER                 a new database (REPLICA=1 waits for the PEER instead)
#   data of a primary, so is PEER    do not start: two primaries would accept different payments
#   REJOIN=rewind                    turn a former primary into a follower of PEER, then stop
#   REJOIN=copy                      the same, but delete all data here and copy everything
set -eu

export PGCONNECT_TIMEOUT=3
[ $# -gt 0 ] || set -- postgres
slot=$(echo "$NODE" | tr - _)

# The password must not be an argument of a process.
export PGPASSWORD="$REPLICATION_PASSWORD"
peer_is_primary() {
    [ "$(psql -h "$PEER" -U replicator -d "$POSTGRES_DB" -Atc 'SELECT pg_is_in_recovery()' 2> /dev/null)" = f ]
}

follow_peer() {
    cat >> "$PGDATA/postgresql.auto.conf" <<EOF
primary_conninfo = 'host=$PEER user=replicator password=$REPLICATION_PASSWORD application_name=$NODE'
primary_slot_name = '$slot'
EOF
    touch "$PGDATA/standby.signal"
    chown postgres:postgres "$PGDATA/standby.signal" "$PGDATA/postgresql.auto.conf"
}

# With a slot the primary keeps the log until this server has it, also while it is away (up to max_slot_wal_keep_size).
create_slot() {
    psql -h "$PEER" -U replicator -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -qAt > /dev/null <<EOF
SELECT pg_create_physical_replication_slot('$slot', true)
WHERE NOT EXISTS (SELECT FROM pg_replication_slots WHERE slot_name = '$slot');
EOF
}

copy_peer() {
    create_slot
    mkdir -p "$PGDATA"
    chown -R postgres:postgres "$PGDATA"
    chmod 700 "$PGDATA"
    gosu postgres pg_basebackup -h "$PEER" -U replicator -D "$PGDATA" -S "$slot" -X stream -c fast
    follow_peer
}

if [ -n "${REJOIN:-}" ]; then
    peer_is_primary || { echo "$PEER is not a running primary"; exit 1; }
    [ ! -f "$PGDATA/standby.signal" ] || { echo "$NODE follows already"; exit 0; }
    if [ "$REJOIN" = copy ]; then
        find "$PGDATA" -mindepth 1 -delete
        copy_peer
        exit 0
    fi
    create_slot
    # It first recovers from the crash, and that would delete the log it needs next.
    echo "wal_keep_size = '1GB'" >> "$PGDATA/postgresql.auto.conf"
    # Takes back what only this server has, and copies the pages that changed since the two went separate ways.
    PGPASSWORD="$POSTGRES_PASSWORD" gosu postgres pg_rewind --target-pgdata="$PGDATA" --progress \
        --source-server="host=$PEER user=$POSTGRES_USER dbname=$POSTGRES_DB"
    follow_peer
    exit 0
fi

if [ ! -s "$PGDATA/PG_VERSION" ]; then
    until peer_is_primary; do
        [ "${REPLICA:-}" = 1 ] || break
        echo "Waiting for $PEER"
        sleep 2
    done
    if peer_is_primary; then
        copy_peer
    fi
elif [ ! -f "$PGDATA/standby.signal" ] && peer_is_primary; then
    echo "$PEER is the primary now. This server may have payments that $PEER does not have, so it does not start."
    echo "To give them up and follow $PEER: scripts/postgres-replica.ps1 -Action Rejoin"
    exit 1
fi

unset PGPASSWORD
# The same settings on both, because either can become the primary. wal_keep_size: pg_rewind needs the log back to the
# last checkpoint that both have in common.
exec docker-entrypoint.sh "$@" -c hba_file=/replication/pg_hba.conf -c max_slot_wal_keep_size=2GB -c wal_keep_size=1GB
