# Logical replication slots and WAL lag

**English** · [ภาษาไทย](../../th/concepts/replication-slots.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Publication and change data capture

## What keeps a change available when Debezium disconnects?

A logical replication slot tracks progress through the database log. PostgreSQL retains log data that a reader may still need. That allows a connector to resume, but retained data can grow while a reader is stopped.

```mermaid
flowchart TD
    N0["PostgreSQL writes WAL"] --> N1["Slot retains needed log"]
    N2["Active connector"] --> N3["Progress advances"] --> N4["Older log can be released"]
    N5["Stopped connector"] --> N6["Retained log grows"] --> N7["Storage pressure"]
```

## How the wallet implements it

[slot.sh · L7–8](../../../infra/cdc/slot.sh#L7-L8)

```bash
SELECT pg_create_logical_replication_slot('wallet_outbox', 'pgoutput')
WHERE NOT EXISTS (SELECT FROM pg_replication_slots WHERE slot_name = 'wallet_outbox');
```

The setup script creates the `wallet_outbox` slot if it is missing. The [backend startup dependency](../../../docker-compose.cdc.yml#L30-L35) puts slot creation before the backend. The slot tracks a position, while the [publication](outbox-routing.md) selects eligible inserts.

[cdc.rules.yml · L6–17](../../../infra/prometheus/cdc/cdc.rules.yml#L6-L17)

```yaml
- alert: OutboxSlotInactive
  expr: pg_replication_slots_active{slot_name="wallet_outbox"} == 0
  for: 1m
  labels: {severity: critical}
  annotations:
    summary: "Debezium does not read the log: events wait, and PostgreSQL keeps its log until the disk is full"
- alert: OutboxSlotLagging
  expr: pg_replication_slots_pg_wal_lsn_diff{slot_name="wallet_outbox"} > 256 * 1024 * 1024
  for: 5m
  labels: {severity: warning}
  annotations:
    summary: "Debezium is {{ $value | humanize1024 }}B of log behind"
```

With CDC and monitoring enabled, an inactive slot for one minute is critical. A reported distance above 256 MiB for five minutes triggers a warning. These measurements describe log position and activity, not a count of undelivered payments.

## What to check

Compare [OutboxSlotInactive](../../observability/runbook.md#outboxslotinactive) and [OutboxSlotLagging](../../observability/runbook.md#outboxslotlagging). A connected reader can be falling behind. Dropping a slot discards its recovery position and is unsafe as a routine response to lag.

---

Previous · [Outbox publication filters](outbox-routing.md) · Next · [Kafka Connect and source offsets](kafka-connect.md)
