# Runbook

What to do when an alert arrives. There is one section per alert, with the alert's name as the heading;
`scripts/check-runbook.mjs` fails when one is missing. Rules: `infra/prometheus/alerts.yml` and the `*.rules.yml` in the
folders next to it. Routing: `infra/alertmanager/alertmanager.yml`.

| Page | Address |
|---|---|
| Messages (mock) | http://localhost:9099 |
| Alertmanager: active alerts, silences | http://localhost:9093 |
| Prometheus: rules and queries | http://localhost:9091/alerts |
| Grafana: dashboards and logs | http://localhost:3006 |

**Silence** an alert while you work on its cause, always with an end and a reason:

```powershell
docker compose exec alertmanager amtool --alertmanager.url=http://localhost:9093 silence add alertname=RedisDown --duration=30m --author=me --comment="Upgrading Redis"
```

## Money

Do not repair balances by hand. Stop, find the cause, and correct with a new ledger entry.

### LedgerReconciliationMismatch
A wallet's balance differs from the sum of its ledger entries. Freeze the wallet in the admin page. The wallet ids are in
the ERROR log of `LedgerReconciliationJob`. Compare `ledger.ledger_entries` with the transfers and top-ups of that wallet.

### LedgerInvariantViolation
A transfer lacks one of its two entries, or the system total is wrong. The same log names the check that failed.

### LedgerReconciliationStale
The check has not finished for an hour, so nobody knows whether the balances are right. Look for errors of
`LedgerReconciliationJob` and for long transactions.

### AuditChainBroken
A sealed audit row was changed or deleted, or `AUDIT_CHAIN_KEY` / `TOTP_ENCRYPTION_KEY` changed. First rule out the key.
Otherwise keep the database as evidence: take a backup before anything else. `ARCHIVE_SEAL_MISMATCH` means that an entry
of `audit.audit_archives` was changed; the archived file itself has the rows and its SHA-256 as the name.

### AuditChainSealingStalled
New audit rows are not protected yet. Look for errors of `AuditChainJob`.

## Other bank

The money is safe in these cases, but one of two banks holds the wrong record of it. Never refund by hand while the
other bank may still pay: the customer would get the money twice.

### BankTransferStuck
The other bank does not answer, or answers "still working on it" even to the cancellation. Look at the INFO log
("still open") of `SettleBankTransfersUseCase` and at `OTHER_BANK_URL`. Nothing to repair: the service keeps asking and
ends the transfer by itself. If the other bank is up, ask it about the id of the transfer.

### BankReconciliationDifferences
`POST /api/v1/admin/bank-reconciliation?day=` lists the payments. `UNKNOWN_HERE`: it paid something this wallet never
asked for. `NOT_COMPLETED_HERE`: it paid, and here the transfer is open or refunded; refunded means that the customer
has the money twice. `MISSING_THERE`: completed here, not in its list. `AMOUNT_DIFFERS`: the amounts differ. Settle it
with the other bank and correct it with a new ledger entry.

### BankReconciliationStale
The other bank gave no list for three hours. Look at the WARN log of `BankTransferJobs`.

## Messages

Events wait in the outbox or in Kafka; none is lost while you look for the cause.

### OutboxPublisherLagging
Usually Kafka is down. If it is up, look at the errors of `OutboxEventPublisher`.

### OutboxBacklogGrowing
Events are written faster than they leave. See `OutboxPublisherLagging`.

### KafkaDeadLetterRecords
A record failed after all retries. `scripts/dead-letters.ps1` lists it with its reason; the ERROR log has the details. Fix
the cause first, then run it with `-Action Replay`. Consumers ignore events they already handled. Emails are only kept for
one day.

### OutboxSlotInactive
Only with `docker-compose.cdc.yml`. Debezium does not read the log: `docker compose logs connect`. Events wait and none is
lost, but PostgreSQL keeps its log for it until the disk is full. If Debezium is not coming back, start the backend with
`OUTBOX_PUBLISHER=app`. The events that are still in the log are lost when the slot is dropped, so let Debezium catch up
first.

### OutboxSlotLagging
Debezium runs but cannot keep up, or it does not confirm. Look for errors in its log and at Kafka.

### KafkaBrokerDown
`docker compose ps kafka`, then its logs. Transfers go on without it. Codes by email do not arrive.

### KafkaUnderReplicated
One of several brokers is down or behind. Everything still works, but do not restart another broker now: with two of
three down, events cannot be written and wait in the outbox. `docker compose ps`, then the log of the missing broker.

### KafkaConsumerMissing
A consumer group has no members: the application is down or its consumers stopped. Look at the application's log.

### KafkaConsumerLagHigh
Consumers are behind. Is one slow (Grafana, Kafka dashboard) or did the traffic grow?

### KafkaConsumerLagIncreasing
The same, noticed earlier: the lag has grown for ten minutes.

## Service levels

See [slo.md](slo.md) for the meaning. The label `slo` names the objective.

### ErrorBudgetBurnFast
Sending money fails or is slow for many people right now. Did a new version start? Then go back to the old one first and
look for the cause later. Otherwise look at the other alerts and at Grafana (Logs, level ERROR).

### ErrorBudgetBurnSlow
Nothing urgent, but at this rate the objective will be missed. Look for the most frequent error of the last days.

## Applications

### WalletBackendDown
Nobody can use the wallet. `docker compose ps backend`, then its log. If it fails at the start, the last lines name the
missing setting or the failed migration.

### NotificationServiceDown
Transfers work, but codes and notifications wait in Kafka until the service is back.

### HighServerErrorRate
Find the failing requests in Grafana (Logs dashboard, level ERROR), then follow the trace id.

### HighP95Latency
Compare with the PostgreSQL dashboard: lock waits, the connection pool, long transactions.

### RateLimitStoreErrors
Redis does not answer. Limits still apply, but per instance. See `RedisDown`.

### RateLimitCircuitOpen
The same for more than two minutes.

## PostgreSQL

The label `server` tells which one: `wallet` or `notification`.

### PostgreSQLDown
`docker compose ps`, then the log of that server. If it is up, the exporter or its password is the problem: run the
`monitor-db-init` service again.

### PostgreSQLDeadlockDetected
PostgreSQL cancelled one of the transactions. Its log has both statements. Every transaction must lock wallets in the
order of their ids.

### PostgreSQLHighConnections
Something holds connections. Look at the state "idle in transaction" on the dashboard.

### PostgreSQLLongTransaction
Find it in `pg_stat_activity` by `xact_start`. It keeps locks and stops the cleanup of old rows.

### PostgreSQLLockWaiting
`SELECT pid, pg_blocking_pids(pid), query FROM pg_stat_activity WHERE wait_event_type = 'Lock'` shows who waits for whom.

### PostgreSQLArchivingFailed
The log cannot be copied to the archive (docker-compose.pitr.yml): usually the archive is full or not writable. The
PostgreSQL log has the reason. Fix it soon. Until then you cannot return to later moments, and the log fills the disk of
the database. Take a new base backup afterwards (`scripts/pitr-backup.ps1`).

### ReplicaNotFollowing
Only with `docker-compose.replica.yml`. `scripts/postgres-replica.ps1` shows both servers. After a failover, bring the old
primary back with `-Action Rejoin`. If payments hang, the mode is synchronous: `-Action Async` lets them continue without a
second copy.

### ReplicaLagging
The follower is too slow or its network is. Do not fail over now, if the primary still works.

### BackupTooOld
Only with `docker-compose.backup.yml`. No backup passed its restore check for two intervals. `docker compose logs backup`
has the reason. "BAD BACKUP" with wrong balances means that the database itself is wrong: see
`LedgerReconciliationMismatch`. The bad file is kept as `/backups/<database>.bad`.

### BackupMonitoringDown
`docker compose ps backup-metrics`. The backups may be fine: look at the log of `backup`.

### PartitionMissing
Rows of `ledger_entries` or `audit_logs` are in the default partition, because their month has none. Nothing is lost, but
that month cannot be created any more while they are there. In one transaction: detach the default partition, create the
month with `shared.add_month_partitions`, insert the rows again, and attach the empty default partition.

### PartitionJobStalled
Look for errors of `PartitionJob`. There are partitions for three months, so there is time.

### HikariPoolExhaustion
Requests wait for a connection. Usually a consequence of slow queries or lock waits, so a larger pool rarely helps.

## Redis

The wallet works without Redis: limits are then counted per instance and reports come from the database.

### RedisDown
`docker compose ps redis`, then its log.

### RedisHighMemoryUsage
Keys should all expire. Look for the largest ones with `redis-cli --bigkeys`.

### RedisEvictionsDetected
Memory is full and Redis deletes keys, also the counters of the rate limits.

### RedisRejectedConnections
The connection limit was reached. Look for clients that do not close their connections (`CLIENT LIST`).

### RedisBlockedClients
A client waits in a blocking command. The wallet uses none, so find out which client it is.
