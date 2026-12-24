# สถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์

[English](../../en/concepts/event-driven-architecture.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## ทำไมผู้โอนเห็นใบเสร็จก่อนผู้รับเห็นแจ้งเตือน?

การโอนเงินที่เสร็จสิ้นเป็นข้อเท็จจริงที่ส่วนต่างๆ ของกระเป๋าดูแล การบริการส่งบันทึกข้อเท็จจริงนั้นครั้งเดียว รายงาน ความเสี่ยง และการแจ้งเตือนตัดสินใจแยกกันว่าจะทำอย่างไรกับมัน แต่ละส่วนสามารถเสร็จสิ้นในเวลาต่างกัน

```mermaid
flowchart TD
    N0["การโอนทำรายการแล้ว"] --> N1["Outbox"] --> N2["เหตุการณ์ที่เสร็จสิ้น"]
    N2 --> N3["สรุปประจำวัน"]
    N2 --> N4["การประเมินความเสี่ยง"]
    N2 --> N5["กล่องจดหมายแจ้งเตือน"] --> N6["อัปเดตแบบเรียลไทม์"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

กระเป๋าแยกแยะข้อเท็จจริงเช่น การโอนเงินที่เสร็จสิ้นและการย้อนกลับออกจากคำขอส่งอีเมลหรือการแจ้งเตือน หัวข้อคือสตรีมที่มีชื่อ ชื่อของมันอธิบายว่าผู้รับสามารถคาดหวังที่จะอ่านอะไร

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

บริการแจ้งเตือนอ่านการเสร็จสิ้น ตรวจสอบซ้ำ และสร้างรายการกล่องรับสำหรับผู้รับ การอัปเดตแบบสดเป็นแบบพยายามดีที่สุด ผู้รับออฟไลน์สามารถอ่านรายการที่บันทึกไว้ทีหลัง ผู้ฟังไม่ตัดสินใจว่าเงินถูกหักสำเร็จหรือไม่

## วิธีตรวจสอบ

เปรียบเทียบการแจ้งเตือนกับ [ผู้ฟังความเสี่ยง](../../../backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java#L39-L52) เหตุการณ์หนึ่งกระตุ้นการกระทำต่างกัน เมื่อมีใบเสร็จแต่ไม่มีเสียงเตือน ให้ทำตาม [การสอบสวนการส่งมอบ](../concepts.md#finding-a-delay) ก่อนเริ่มการชำระเงินอีกครั้ง

---

ก่อนหน้า · [คู่มือรับมือการแจ้งเตือนและการตรวจความครบถ้วน](alert-runbooks.md) · ถัดไป · [การแบ่งงานด้วย Kafka Consumer Group](kafka-consumer-groups.md)
