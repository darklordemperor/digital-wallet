# ความสอดคล้องของรายงานเมื่อประมวลผลครบ

[English](../../en/concepts/eventual-consistency.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## ทำไมรายงานรายวันจึงอาจไม่ตรงกับยอดกระเป๋าเงินชั่วคราว?

ยอดเงินเปลี่ยนแปลงภายในธุรกรรมการโอน สรุปประจำวันเป็นมุมมองที่ดูแลแยกต่างหากที่สร้างจากเหตุการณ์ ช่องว่างระหว่างทั้งสองอาจเป็นปกติในขณะที่ Kafka หรือ Consumer กำลังตามทัน เหตุการณ์ที่หายไปอย่างถาวรต้องการการสอบสวน

```mermaid
flowchart TD
    N0["การโพสต์การโอน"] --> N1["ยอดคงเหลือที่มองเห็นได้"]
    N0 --> N2["เหตุการณ์รอคอย"] --> N3["ผู้ฟังสรุป"] --> N4["อัปเดตข้อมูลรายงาน"]
    N3 --> N5["ผ่านการประมวลผลแล้ว"] --> N6["ข้ามการทำซ้ำ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

ผู้รับฟังสรุปอ่านเหตุการณ์ที่เสร็จสิ้นและพยายามบันทึก ID ของมันในธุรกรรม เหตุการณ์ซ้ำปรากฏก่อนที่ผลรวมจะเปลี่ยนแปลง เหตุการณ์ใหม่จึงยังคงไปยังการอัปเดตในธุรกรรมเดียวกัน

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

การประเมินความเสี่ยงมีกลุ่มและธุรกรรมของตัวเอง แม้ทั้งผู้รับฟังจะใช้ ID เหตุการณ์เดียวกัน แต่ความคืบหน้าในกลุ่มหนึ่งไม่ส่งสัญญาณการเสร็จสิ้นในกลุ่มอื่น ผู้จัดการความเสี่ยงใช้เวลาคือเวลาของเหตุการณ์เมื่อมีข้อมูล

## วิธีตรวจสอบ

เปรียบเทียบ [การติดตามงานค้างของ Kafka Consumer](consumer-lag.md) และ [การลองใหม่และ Dead Letter Topic ใน Kafka](dead-letter.md) ก่อนที่จะถือว่าการบันทึกรายงานที่หายไปคือเงินที่สูญเสียไป กลุ่มสามารถก้าวหน้าผ่านเหตุการณ์ที่ล้มเหลวซึ่งถูกส่งไปยังหัวข้อ dead-letter ได้ อย่าซ่อมแซมรายงานโดยการส่งการชำระเงินครั้งที่สอง

---

ก่อนหน้า · [การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน](at-least-once.md) · ถัดไป · [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](change-data-capture.md)
