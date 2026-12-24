# Kafka consumer groups

**English** · [ภาษาไทย](../../th/concepts/kafka-consumer-groups.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## Do three consumers divide the payments between them?

Three independent groups each need to see the same completed payment. Inside one group, copies of a listener divide the topic partitions. Across groups, each group tracks its own progress. A slow risk listener can fall behind while the inbox stays current.

```mermaid
flowchart TD
    N0["Transfer completed topic"] --> N1["wallet-summary-group"] --> N2["Reporting"]
    N0 --> N3["wallet-risk-group"] --> N4["Risk checks"]
    N0 --> N5["wallet-notification-group"] --> N6["Recipient inbox"]
```

## How the wallet implements it

[wallet.transfer.completed.v1.schema.json · L4–5](../../events/wallet.transfer.completed.v1.schema.json#L4-L5)

```json
"title": "wallet.transfer.completed (v1)",
"description": "Published through the transactional outbox after a transfer commits. Key = transferId. Consumers: wallet-notification-group (notification service), wallet-summary-group, wallet-risk-group. Adding an optional property is compatible; removing, renaming or retyping one needs a new topic version.",
```

The contract lists all three group names. For a [three-partition topic](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L59-L64), at most three consumers in one group can own partitions of that topic at once. A fourth member may be idle for this topic or handle another subscription.

[NotificationConsumers.java · L30–34](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L30-L34)

```java
private static final Logger log = LoggerFactory.getLogger(NotificationConsumers.class);
/** The group of the consumer in the old module: this service goes on from the offsets it left. */
static final String CONSUMER_GROUP = "wallet-notification-group";

static final String EVENT_ID_HEADER = "X-Event-Id";
```

The extracted service keeps the group name of the old notification module. Reusing it allows the service to continue from available committed offsets. A new group has its own progress and could read old records under the configured reset policy.

## What to check

Compare [the summary group](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L22) and [risk group](../../../backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java#L24). Giving both jobs the same group would divide assignments between different handlers, leaving some transfers without one of the intended effects.

---

Previous · [Event-driven architecture](event-driven-architecture.md) · Next · [Record keys, event IDs and offsets](kafka-event-identity.md)
