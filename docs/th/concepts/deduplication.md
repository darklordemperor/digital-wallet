# การป้องกัน Consumer ประมวลผลซ้ำ

[English](../../en/concepts/deduplication.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · โครงสร้างพื้นฐานและการส่งข้อมูล

## ถ้าเหตุการณ์เดียวกันมาถึงสองครั้งจะเกิดอะไรขึ้น?

ผู้เผยแพร่อาจสูญเสียการยืนยันหลังจาก Kafka รับข้อความแล้ว การส่งมอบสองครั้งอาจอธิบายการโอนย้ายเดียว บริการแจ้งเตือนบันทึกเหตุการณ์ที่กลุ่มของมันได้ประมวลผลไปแล้ว เพื่อไม่ให้การเล่นซ้ำสร้างรายการกล่องรับจดหมายที่สอง

```mermaid
flowchart TD
    N0["อ่าน Event ID"] --> N1["ตรวจสอบกลุ่มและ ID"]
    N1 --> N2["ผ่านการประมวลผลแล้ว"] --> N3["ส่งกลับ"]
    N1 --> N4["การจัดส่งครั้งแรก"] --> N5["บันทึกการแจ้งเตือน"] --> N6["ยืนยันธุรกรรม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[NotificationConsumers.java · L104–113](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L104-L113)

```java
private boolean isNew(ConsumerRecord<String, String> record, UUID fallbackId) {
    Header header = record.headers().lastHeader(EVENT_ID_HEADER);
    UUID eventId = header == null || header.value() == null
            ? fallbackId
            : UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
    if (eventId == null) {
        throw new IllegalArgumentException("Record on " + record.topic() + " has no " + EVENT_ID_HEADER);
    }
    return processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId);
}
```

อัตลักษณ์ปกติมาจากส่วนหัวเหตุการณ์ ตัวจัดการโอนย้ายให้ ID โอนย้ายสำรองเมื่อส่วนหัวหายไป หากไม่มีอัตลักษณ์ใด ๆ ตัวช่วยจะปฏิเสธบันทึก การกำหนดขอบเขตตามกลุ่มให้กลุ่มอื่นประมวลผลได้อย่างอิสระ

[NotificationConsumers.java · L63–77](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L63-L77)

```java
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

Listener เป็นแบบ transactional [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](dead-letter-replay.md) สามารถเข้าถึงกลุ่มทั้งหมดได้อีกครั้ง ดังนั้นการตรวจสอบนี้จึงปกป้องกลุ่มที่สำเร็จไปแล้วด้วยซ้ำ การซ้ำซ้อนจะเกิดขึ้นก่อนการสร้างการแจ้งเตือน ในเหตุการณ์ใหม่ marker และฐานข้อมูลจะทำงานในธุรกรรมเดียวกัน การอัปเดตแบบสดจะจัดการหลังจาก commit

## วิธีตรวจสอบ

เปรียบเทียบคีย์นี้กับ [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](idempotency.md) การลองใหม่ HTTP ควรนำคีย์การชำระเงินกลับมาใช้ใหม่ การเล่นซ้ำ Kafka ควรเก็บรักษา Event ID การตรวจสอบเหล่านี้ปกป้องการเขียนฐานข้อมูลที่แตกต่างกัน

---

ก่อนหน้า · [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](kafka.md) · ถัดไป · [การกระจายข้อความด้วย Redis Pub/Sub](redis.md)
