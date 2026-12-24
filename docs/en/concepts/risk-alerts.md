# Post-transfer risk alerts

**English** · [ภาษาไทย](../../th/concepts/risk-alerts.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payment policies and automation

## Why might a completed transfer appear in an administrator’s review queue?

Some rules evaluate a pattern of activity after money has moved. The wallet records an alert for review when a transfer reaches a large share of the daily limit or many transfers occur close together. A flag alone does not reverse the payment.

```mermaid
flowchart TD
    N0["Committed transfer"] --> N1["Kafka consumer"] --> N2["Check event identity"] --> N3["Evaluate rules"]
    N3 --> N4["Large share of limit"] --> N5["Review queue"]
    N3 --> N6["Rapid transfers"] --> N5
```

## How the wallet implements it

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

A separate consumer processes the completed event. The processed-event marker and the risk evaluation share a transaction. A repeated delivery can therefore exit before another evaluation.

[RiskAlertUseCase.java · L69–93](../../../backend/src/main/java/com/example/wallet/risk/application/usecase/RiskAlertUseCase.java#L69-L93)

```java
BigDecimal effectiveLimit =
        walletAccounts.findDailyTransferLimit(senderWalletId).orElse(defaultDailyLimit);
BigDecimal highThreshold = effectiveLimit.multiply(HIGH_AMOUNT_THRESHOLD);
if (amount.compareTo(highThreshold) >= 0) {
    riskAlertRepository.insert(
            senderUserId,
            senderWalletId,
            transferId,
            "HIGH_AMOUNT_RATIO",
            "HIGH",
            "Single transfer of " + amount.toPlainString() + " THB is >= 80% of daily limit ("
                    + effectiveLimit.toPlainString() + " THB).");
}

long recentCount =
        transferActivity.countSentBetween(senderWalletId, occurredAt.minus(VELOCITY_WINDOW), occurredAt);
if (recentCount >= VELOCITY_BURST_COUNT) {
    riskAlertRepository.insert(
            senderUserId,
            senderWalletId,
            transferId,
            "VELOCITY_BURST",
            "MEDIUM",
            recentCount + " outgoing transfers within 60 seconds.");
}
```

The large-payment rule compares one payment with 80% of the effective daily limit. The velocity rule uses [three transfers in a 60-second window](../../../backend/src/main/java/com/example/wallet/risk/application/usecase/RiskAlertUseCase.java#L32-L34). The checks are independent, so the same transfer can meet both conditions.

## What to check

Compare a 900 THB transfer with a 1,000 THB daily limit and no prior spending. It can pass the limit check and still trigger review. The [administrator actions](../../../backend/src/main/java/com/example/wallet/risk/application/usecase/RiskAlertUseCase.java#L120-L141) are separate decisions.

---

Previous · [Daily transfer limits](daily-limits.md) · Next · [Scheduled payments and worker coordination](scheduled-transfers.md)
