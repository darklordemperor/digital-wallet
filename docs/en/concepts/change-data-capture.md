# Change data capture with Debezium

**English** · [ภาษาไทย](../../th/concepts/change-data-capture.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Publication and change data capture

## Who sends a transfer event when the application publisher is switched off for new rows?

Change data capture, or CDC, reads committed changes from PostgreSQL’s write-ahead log. The wallet still writes the outbox in its payment transaction. The optional Compose overlay gives Debezium responsibility for delivering new CDC events to Kafka.

```mermaid
flowchart TD
    N0["Transfer transaction"] --> N1["Committed outbox insert"] --> N2["PostgreSQL logical log"] --> N3["Debezium connector"] --> N4["Kafka"]
    N5["Rolled back transfer"] --> N6["No committed event"]
```

## How the wallet implements it

[application.yml · L126–131](../../../backend/src/main/resources/application.yml#L126-L131)

```yaml
outbox:
  # app: this application sends the events. cdc: Debezium does (docker-compose.cdc.yml).
  publisher: ${OUTBOX_PUBLISHER:app}
  # Events leave right after their commit; this regular run picks up what was missed (restart, Kafka outage).
  poll-delay-ms: 1000
  publish-after-commit: ${OUTBOX_PUBLISH_AFTER_COMMIT:true}
```

The default mode is app. Here the [application publisher](outbox.md) looks for pending rows. The overlay sets `OUTBOX_PUBLISHER` to cdc after creating a replication slot. Changing the setting alone cannot start a connector.

[register.mjs · L10–20](../../../infra/cdc/register.mjs#L10-L20)

```javascript
'plugin.name': 'pgoutput',
'slot.name': 'wallet_outbox',
'publication.name': 'wallet_outbox',
'publication.autocreate.mode': 'disabled',
'table.include.list': 'shared.outbox_events',
// Only what is in the log. Older events were sent by the application.
'snapshot.mode': 'no_data',
// Other tables fill the log too. This tells PostgreSQL regularly how much of it is no longer needed.
'heartbeat.interval.ms': '10000',
// Wait less for more changes: the default is 500 ms.
'poll.interval.ms': '50',
```

The connector uses `pgoutput` and an existing slot and publication. It watches only `shared.outbox_events`. The `no_data` snapshot mode skips copying historical table contents. Previously pending application rows still need their own publishing path.

## What to check

Follow the [Compose dependencies](../../../docker-compose.cdc.yml#L30-L45). The overlay documents incompatibilities with the PITR and replica overlays. For a delayed CDC event, check the [replication slot](replication-slots.md) before relying on the pending-row count.

---

Previous · [Eventual consistency and reporting](eventual-consistency.md) · Next · [Outbox publication filters](outbox-routing.md)
