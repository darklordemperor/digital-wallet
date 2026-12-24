# Event-driven architecture

**English** · [ภาษาไทย](../../th/concepts/event-driven-architecture.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## Why can a receipt arrive before the recipient sees a notification?

A completed transfer is a fact several parts of the wallet care about. The sending service records that fact once. Reporting, risk and notifications decide independently what to do with it. Each can finish at a different time.

```mermaid
flowchart TD
    N0["Transfer commits"] --> N1["Outbox"] --> N2["Completed event"]
    N2 --> N3["Daily summary"]
    N2 --> N4["Risk evaluation"]
    N2 --> N5["Notification inbox"] --> N6["Live update"]
```

## How the wallet implements it

[KafkaConfig.java · L28–36](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L28-L36)

```java
public static final String TRANSFER_COMPLETED_TOPIC = "wallet.transfer.completed";
public static final String TRANSFER_COMPLETED_DLT = "wallet.transfer.completed.DLT";
public static final String TRANSFER_REVERSED_TOPIC = "wallet.transfer.reversed";
public static final String TRANSFER_REVERSED_DLT = "wallet.transfer.reversed.DLT";

/** Consumed by the notification service, which declares these and their dead letter topics as well. */
public static final String NOTIFICATION_REQUESTED_TOPIC = "wallet.notification.requested";

public static final String EMAIL_REQUESTED_TOPIC = "wallet.email.requested";
```

The wallet distinguishes facts such as transfer completion and reversal from requests to deliver an email or a notification. A topic is a named stream. Its name describes what a subscriber can expect to read.

[NotificationConsumers.java · L58–73](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L58-L73)

```java
/** Stores a "money received" notification for the recipient and pushes it live over SSE. */
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    log.info("Processing transfer notification from {}", record.topic());
    TransferCompleted event = objectMapper.readValue(record.value(), TransferCompleted.class);
    if (!isNew(record, event.transferId())) {
        return;
    }
    // Best effort: users who are offline see it in their inbox instead.
    notificationsUseCase
            .transferReceived(
                    event.toUserId(), event.senderName(), event.transferId(), event.amount(), event.currency())
            .ifPresent(n -> events.publishEvent(
                    new LiveUpdate(event.toUserId(), "transfer-received", LiveNotification.from(n, event))));
}
```

The notification service reads the completion, checks for a duplicate and creates an inbox item for the recipient. The live update is best effort. An offline recipient can read the stored item later. The listener does not decide whether the debit succeeded.

## What to check

Compare the notification with [the risk listener](../../../backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java#L39-L52). One event triggers different actions. When a receipt exists but no alert appears, follow [the delivery investigation](../concepts.md#finding-a-delay) before starting another payment.

---

Previous · [Alert runbooks and coverage checks](alert-runbooks.md) · Next · [Kafka consumer groups](kafka-consumer-groups.md)
