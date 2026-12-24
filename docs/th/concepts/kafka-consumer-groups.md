# การแบ่งงานด้วย Kafka Consumer Group

[English](../../en/concepts/kafka-consumer-groups.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## Consumer สามกลุ่มแบ่งรายการโอนกันประมวลผลหรือไม่?

กลุ่มอิสระสามกลุ่มต้องการเห็นชำระเงินที่เสร็จสมบูรณ์เดียวกัน ภายในกลุ่มหนึ่ง คัดลอก listener แบ่ง topic partitions ระหว่างกัน ระหว่างกลุ่ม แต่ละกลุ่มติดตามความคืบหน้าของตัวเอง ผู้ฟังช้ามีความเสี่ยงที่จะตามไม่ทันในขณะที่ inbox ยังคงทันสมัย

```mermaid
flowchart TD
    N0["หัวข้อการโอนเสร็จสิ้น"] --> N1["wallet-summary-group"] --> N2["Reporting"]
    N0 --> N3["wallet-risk-group"] --> N4["การตรวจสอบความเสี่ยง"]
    N0 --> N5["wallet-notification-group"] --> N6["กล่องจดหมายผู้รับ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[wallet.transfer.completed.v1.schema.json · L4–5](../../events/wallet.transfer.completed.v1.schema.json#L4-L5)

```json
"title": "wallet.transfer.completed (v1)",
"description": "Published through the transactional outbox after a transfer commits. Key = transferId. Consumers: wallet-notification-group (notification service), wallet-summary-group, wallet-risk-group. Adding an optional property is compatible; removing, renaming or retyping one needs a new topic version.",
```

สัญญาระบุชื่อกลุ่มทั้งสาม สำหรับ [หัวข้อสามส่วน](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L59-L64) Consumer สูงสุดสามคนในกลุ่มเดียวสามารถเป็นเจ้าของ partitions ของหัวข้อนั้นพร้อมกันได้ สมาชิกคนที่สี่อาจไม่ทำงานสำหรับหัวข้อนี้หรือจัดการการสมัครรับข้อมูลอื่น

[NotificationConsumers.java · L30–34](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L30-L34)

```java
private static final Logger log = LoggerFactory.getLogger(NotificationConsumers.class);
/** The group of the consumer in the old module: this service goes on from the offsets it left. */
static final String CONSUMER_GROUP = "wallet-notification-group";

static final String EVENT_ID_HEADER = "X-Event-Id";
```

บริการที่ดึงออกเก็บชื่อกลุ่มของโมดูลการแจ้งเตือนเก่าไว้ การนำกลับมาใช้ใหม่ช่วยให้บริการสามารถดำเนินการต่อจาก committed offsets ที่มีอยู่ กลุ่มใหม่มีความคืบหน้าของตัวเองและอาจอ่านบันทึกเก่าภายใต้การตั้งค่า reset policy

## วิธีตรวจสอบ

เปรียบเทียบ [กลุ่มสรุป](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L22) และ [กลุ่มความเสี่ยง](../../../backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java#L24) การมอบงานทั้งสองให้กลุ่มเดียวกันจะแบ่งการมอบหมายระหว่างตัวจัดการต่างกัน ทำให้การโอนบางส่วนขาดผลลัพธ์ที่คาดหวัง

---

ก่อนหน้า · [สถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์](event-driven-architecture.md) · ถัดไป · [คีย์ของข้อความ รหัสเหตุการณ์ และ Offset](kafka-event-identity.md)
