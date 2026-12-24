# Eventual consistency and reporting

**English** · [ภาษาไทย](../../th/concepts/eventual-consistency.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## Why can a daily report briefly disagree with a wallet balance?

Balances change inside the transfer transaction. The daily summary is a separately maintained view built from events. A gap between the two can be normal while Kafka or a consumer catches up. A permanently missing event requires investigation.

```mermaid
flowchart TD
    N0["Transfer posts"] --> N1["Balance visible"]
    N0 --> N2["Event waits"] --> N3["Summary listener"] --> N4["Update reporting data"]
    N3 --> N5["Already processed"] --> N6["Skip repeat"]
```

## How the wallet implements it

[DailySummaryConsumer.java · L37–45](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L37-L45)

```java
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
    UUID eventId = EventIds.resolve(record, event.transferId());

    if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
        return;
    }
```

The summary listener reads a completed event and attempts to record its ID in a transaction. A duplicate exits before any totals change. A new event continues to the updates in the same transaction.

[RiskAlertConsumer.java · L39–52](../../../backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java#L39-L52)

```java
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
    UUID eventId = EventIds.resolve(record, event.transferId());

    // At-least-once delivery: the dedup row and the alerts commit together, so a redelivery adds nothing.
    if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
        return;
    }
    Instant occurredAt = event.occurredAt() != null ? event.occurredAt() : Instant.now();
    riskAlertUseCase.evaluateTransfer(
            event.fromUserId(), event.fromWalletId(), event.transferId(), event.amount(), occurredAt);
}
```

Risk evaluation has its own group and transaction. Even though both listeners use the same event ID, progress in one group does not signal completion in the other. The risk handler uses the event time when available.

## What to check

Compare [group lag](consumer-lag.md) and [dead letters](dead-letter.md) before treating a missing report entry as lost money. A group can advance past a failed event that was routed to a dead-letter topic. Never repair a report by sending a second payment.

---

Previous · [At-least-once delivery and partial failures](at-least-once.md) · Next · [Change data capture with Debezium](change-data-capture.md)
