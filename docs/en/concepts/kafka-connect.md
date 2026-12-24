# Kafka Connect and source offsets

**English** · [ภาษาไทย](../../th/concepts/kafka-connect.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Publication and change data capture

## What happens if the connector stops after sending a message?

Kafka Connect runs the Debezium task and stores its configuration, source progress and status in separate internal Kafka topics. Source progress answers how far the connector has read PostgreSQL. A consumer group offset answers how far a downstream listener has read Kafka.

```mermaid
flowchart TD
    N0["Database log"] --> N1["Connector task"] --> N2["Send Kafka record"] --> N3["Persist source progress"]
    N2 --> N4["Crash before progress saved"] --> N5["Possible resend"]
```

## How the wallet implements it

[docker-compose.cdc.yml · L47–58](../../../docker-compose.cdc.yml#L47-L58)

```yaml
connect:
  profiles: ["app"]
  image: quay.io/debezium/connect:3.4
  environment:
    BOOTSTRAP_SERVERS: kafka:29092
    GROUP_ID: wallet-connect
    CONFIG_STORAGE_TOPIC: wallet-connect-configs
    OFFSET_STORAGE_TOPIC: wallet-connect-offsets
    STATUS_STORAGE_TOPIC: wallet-connect-status
    # The position in the log. It is written after the messages, so after a crash some are sent twice.
    CONNECT_OFFSET_FLUSH_INTERVAL_MS: 5000
    CONNECT_CONNECTOR_CLIENT_CONFIG_OVERRIDE_POLICY: All
```

The worker uses `wallet-connect` as its group. Its offset flush interval is 5,000 ms. This setting allows a window in which a message has been sent but source progress has yet to be persisted. It does not set a maximum delivery time.

[register.mjs · L42–56](../../../infra/cdc/register.mjs#L42-L56)

```javascript
const put = await fetch(`${connector}/config`, {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(config),
});
if (!put.ok) throw new Error(`${put.status} ${await put.text()}`);
for (let i = 0; i < 60; i++) {
  const response = await fetch(`${connector}/status`);
  const status = response.ok ? await response.json() : {};
  const task = status.tasks?.[0];
  if (task?.state === 'RUNNING') {
    console.log('The connector is running');
    process.exit(0);
  }
  if (task?.state === 'FAILED') throw new Error(task.trace);
```

The registration script updates the connector configuration and polls the task status. A successful configuration request and a `RUNNING` task are distinct checks. Neither confirms that a particular payment reached the recipient.

## What to check

Inspect [the registration dependencies](../../../docker-compose.cdc.yml#L71-L83). For a missing record, distinguish a failing task from [source log lag](replication-slots.md) and [consumer lag](consumer-lag.md). A restarted task can publish an already delivered event.

---

Previous · [Logical replication slots and WAL lag](replication-slots.md) · Next · [Debezium outbox event routing](debezium-event-router.md)
