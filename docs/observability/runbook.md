# Runbook

What to do when an alert arrives. There is one section per alert, with the alert's name as the heading;
`scripts/check-runbook.mjs` fails when one is missing. Rules: `infra/prometheus/alerts.yml` and
`infra/prometheus/monitoring/dependencies.rules.yml`. Routing: `infra/alertmanager/alertmanager.yml`.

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
Otherwise keep the database as evidence: take a backup before anything else.

### AuditChainSealingStalled
New audit rows are not protected yet. Look for errors of `AuditChainJob`.

## Messages

Events wait in the outbox or in Kafka; none is lost while you look for the cause.

### OutboxPublisherLagging
Usually Kafka is down. If it is up, look at the errors of `OutboxEventPublisher`.

### OutboxBacklogGrowing
Events are written faster than they leave. See `OutboxPublisherLagging`.

### KafkaDeadLetterRecords
A record failed after all retries. The ERROR log has the reason. Fix the cause first, then send the record again from the
`.DLT` topic; consumers ignore events they already handled.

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
