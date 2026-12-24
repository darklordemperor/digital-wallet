# Event ordering across topics

**English** · [ภาษาไทย](../../th/concepts/event-ordering.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## What happens when a reversal and its original payment reach reporting at different times?

Kafka preserves the order of records within a partition. Completion and reversal use separate topics, so the reporting code cannot rely on a single delivery sequence between them. The date on the event matters even when processing happens days later.

```mermaid
flowchart TD
    N0["Completed event"] --> N1["Use completion date"] --> N2["Add amounts to original UTC day"]
    N3["Reversal event"] --> N4["Use original transfer date"] --> N5["Subtract amounts from original UTC day"]
    N2 --> N6["Daily summary"]
    N5 --> N6
```

## How the wallet implements it

[DailySummaryConsumer.java · L47–53](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L47-L53)

```java
    LocalDate summaryDate = event.occurredAt().atOffset(ZoneOffset.UTC).toLocalDate();
    inLockOrder(
            event.fromWalletId(),
            () -> dailySummaryRepository.recordTransferOut(event.fromWalletId(), summaryDate, event.amount()),
            event.toWalletId(),
            () -> dailySummaryRepository.recordTransferIn(event.toWalletId(), summaryDate, event.amount()));
}
```

A payment just before midnight UTC belongs to that day, even if the consumer runs after midnight. The completion branch adds the amount to outgoing and incoming totals. It orders the two database updates by wallet ID.

[DailySummaryConsumer.java · L65–72](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L65-L72)

```java
    LocalDate summaryDate =
            event.originalTransferAt().atOffset(ZoneOffset.UTC).toLocalDate();
    inLockOrder(
            event.fromWalletId(),
            () -> dailySummaryRepository.subtractTransferOut(event.fromWalletId(), summaryDate, event.amount()),
            event.toWalletId(),
            () -> dailySummaryRepository.subtractTransferIn(event.toWalletId(), summaryDate, event.amount()));
}
```

The reversal subtracts amounts using the original transfer timestamp. Sorting database updates helps competing writers acquire locks consistently. It cannot dictate which Kafka topic the listener reads first.

## What to check

Follow a payment on Monday and a reversal on Tuesday. Both target Monday’s summary. Inspect [the SQL updates](upserts.md) and verify both events were processed before trusting intermediate totals. The payment ledger is authoritative.

---

Previous · [Event schema evolution](event-schema-evolution.md) · Next · [At-least-once delivery and partial failures](at-least-once.md)
