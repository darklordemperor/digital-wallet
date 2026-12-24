#!/bin/sh
# Backs up both databases every BACKUP_INTERVAL_SECONDS, and proves each backup by restoring it. Runs in the "backup"
# container of docker-compose.backup.yml.
#
# The restore goes into a PostgreSQL server of its own inside this container, which lives only for the check: a backup
# that depends on the live server to be readable is not worth much, and the live server has no extra work.
set -u

BACKUPS=/backups
METRICS=/metrics
KEEP=${BACKUP_KEEP:-14}
SCRATCH=/tmp/check
export PGCONNECT_TIMEOUT=10

log() { echo "$(date -u +%FT%TZ) $*"; }

# <file> <database>: restores the dump and prints what is wrong with it; nothing if it is good.
check_restore() {
    rm -rf "$SCRATCH"
    initdb -D "$SCRATCH" -U check --auth=trust --locale=C --encoding=UTF8 > /dev/null 2> /tmp/initdb.log || { echo "initdb failed"; return; }
    # Only reachable inside this container, and without fsync: nobody needs this copy after a crash.
    pg_ctl -D "$SCRATCH" -w -s -l /tmp/check.log -o "-c listen_addresses='' -k /tmp -c fsync=off" start \
        || { echo "scratch server failed"; return; }
    createdb -h /tmp -U check "$2"
    if ! pg_restore -h /tmp -U check -d "$2" --no-owner --exit-on-error "$1" 2> /tmp/restore.log; then
        echo "restore failed: $(tail -n 1 /tmp/restore.log)"
    elif [ "$2" = wallet ]; then
        wrong=$(psql -h /tmp -U check -d "$2" -At -v ON_ERROR_STOP=1 -c "
            SELECT count(*) FROM ledger.wallets w WHERE w.balance <> coalesce(
                (SELECT sum(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END)
                 FROM ledger.ledger_entries l WHERE l.wallet_id = w.id), 0)")
        [ "$wrong" = 0 ] || echo "${wrong:-unknown number of} balances do not match the ledger"
    else
        psql -h /tmp -U check -d "$2" -At -v ON_ERROR_STOP=1 \
            -c "SELECT count(*) FROM notification.notifications" > /dev/null || echo "inbox not readable"
    fi
    pg_ctl -D "$SCRATCH" -s -m immediate stop
    rm -rf "$SCRATCH"
}

# <database>: the user and the password are the same as the name in this project.
backup() {
    started=$(date +%s)
    # Whichever answers, if there is a second server (docker-compose.replica.yml).
    host=postgres,postgres-replica
    [ "$1" = notification ] && host=notification-postgres
    name="$1-$(date -u +%Y%m%dT%H%M%SZ).dump"
    # Under another name until it is proven, so that a *.dump is always a good one.
    if ! PGPASSWORD=$1 pg_dump -Fc --no-owner -h "$host" -U "$1" -d "$1" -f "$BACKUPS/$name.partial"; then
        log "$1: pg_dump failed"
        rm -f "$BACKUPS/$name.partial"
        return 1
    fi
    problem=$(check_restore "$BACKUPS/$name.partial" "$1")
    if [ -n "$problem" ]; then
        log "$1: BAD BACKUP $name: $problem"
        # Kept, to find out why. The next bad one replaces it.
        mv "$BACKUPS/$name.partial" "$BACKUPS/$1.bad"
        return 1
    fi
    mv "$BACKUPS/$name.partial" "$BACKUPS/$name"
    (cd "$BACKUPS" && sha256sum "$name" > "$name.sha256")
    # Names sort by time. Only good backups count, so a series of bad ones never pushes out the last good one.
    ls "$BACKUPS" | grep "^$1-.*\.dump$" | sort -r | tail -n +"$((KEEP + 1))" | while read -r old; do
        rm -f "$BACKUPS/$old" "$BACKUPS/$old.sha256"
    done
    log "$1: $name restored and checked"
    echo "$(date +%s) $(($(date +%s) - started)) $(stat -c %s "$BACKUPS/$name")" > "$BACKUPS/.$1.last"
}

# Read from files, so the time of the last good backup survives a restart of this container. 0 = never.
write_metrics() {
    {
        echo "# TYPE wallet_backup_last_success_timestamp_seconds gauge"
        echo "# TYPE wallet_backup_duration_seconds gauge"
        echo "# TYPE wallet_backup_size_bytes gauge"
        echo "# TYPE wallet_backup_interval_seconds gauge"
        echo "wallet_backup_interval_seconds $BACKUP_INTERVAL_SECONDS"
        for db in wallet notification; do
            time=0 duration=0 size=0
            [ ! -f "$BACKUPS/.$db.last" ] || read -r time duration size < "$BACKUPS/.$db.last"
            echo "wallet_backup_last_success_timestamp_seconds{database=\"$db\"} $time"
            echo "wallet_backup_duration_seconds{database=\"$db\"} $duration"
            echo "wallet_backup_size_bytes{database=\"$db\"} $size"
        done
    } > "$METRICS/metrics.tmp"
    mv "$METRICS/metrics.tmp" "$METRICS/metrics"
}

trap 'exit 0' TERM INT
write_metrics
while true; do
    for db in wallet notification; do
        backup "$db"
        write_metrics
    done
    # In the background, so that "docker stop" does not have to wait for it.
    sleep "$BACKUP_INTERVAL_SECONDS" &
    wait $!
done
