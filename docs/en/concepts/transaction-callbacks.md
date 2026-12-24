# Transaction completion callbacks

**English** · [ภาษาไทย](../../th/concepts/transaction-callbacks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Background work

## How can a publisher learn about a payment only after it commits?

In the application publisher mode, inserting an outbox row can signal a worker. At insert time the transaction could still roll back. The worker therefore waits for the completion status before acting on this signal.

```mermaid
flowchart TD
    N0["Insert outbox row"] --> N1["Application publisher"] --> N2["Register callback"]
    N2 --> N3["Committed"] --> N4["Wake worker"]
    N2 --> N5["Rolled back"] --> N6["Skip wakeup"]
    N0 --> N7["Log based mode"] --> N8["No application signal"]
```

## How the wallet implements it

[JdbcOutboxEventRepository.java · L64–70](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L64-L70)

```java
            .query(this::mapOutboxEvent)
            .single();
    if (!sentFromTheLog) {
        outboxSignal.getObject().eventWritten();
    }
    return event;
}
```

The repository has finished reading the inserted row. In app mode it resolves the worker through `ObjectProvider` and calls `eventWritten`. The [publisher configuration](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L29-L44) also recognizes cdc, where the application skips this notification.

[OutboxPump.java · L46–58](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L46-L58)

```java
@Override
public void eventWritten() {
    if (publishAfterCommit && TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    wake();
                }
            }
        });
    }
}
```

With the shortcut enabled and transaction synchronization active, Spring stores a callback for completion. Only `STATUS_COMMITTED` triggers wake. The callback queues work, so committing a payment does not imply Kafka has already acknowledged it.

## What to check

Compare the commit and rollback cases in [`OutboxPumpTest`](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxPumpTest.java). If the shortcut is disabled, the [scheduled poll](spring-scheduling.md) can still find pending rows in application publisher mode.

---

Previous · [Rollback rules and failed logins](transaction-rollback.md) · Next · [Scheduled polling and worker coordination](spring-scheduling.md)
