# คีย์ของข้อความ รหัสเหตุการณ์ และ Offset

[English](../../en/concepts/kafka-event-identity.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## เลขใดระบุรายการโอน และเลขใดระบุการส่งเหตุการณ์?

ข้อความประกอบด้วยหลายอ้างอิง รหัสโอนระบุการดำเนินการทางธุรกิจ รหัสเหตุการณ์ระบุเหตุการณ์ในกล่องออก Kafka มอบออฟเซ็ตภายในพาร์ติชันของหัวข้อ เหตุการณ์เดียวกันอาจเผยแพร่ซ้ำที่ออฟเซ็ตใหม่

```mermaid
flowchart TD
    N0["ประเภทเหตุการณ์"] --> N1["Topic"]
    N2["รหัสการโอน"] --> N3["คีย์บันทึก"] --> N4["Partition"]
    N5["รหัสแถวกล่องออก"] --> N6["ส่วนหัวเหตุการณ์"] --> N7["ตรวจสอบความซ้ำซ้อน"]
    N4 --> N8["กำหนดออฟเซ็ตเมื่อเพิ่มข้อมูล"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OutboxEventPublisher.java · L94–97](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L94-L97)

```java
private CompletableFuture<?> send(OutboxEvent event) throws Exception {
    ProducerRecord<String, String> record =
            new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
    record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
```

ผู้เผยแพร่แอปพลิเคชันใช้ประเภทเหตุการณ์เป็นหัวข้อ ID รวมเป็นคีย์ และ JSON เป็นค่า กรณีใช้การโอนจ่าย [รหัสโอน](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L240) เป็น ID รวม ส่วนหัวแยกมี ID แถวกล่องออก

[EventIds.java · L14–21](../../../backend/src/main/java/com/example/wallet/shared/adapter/in/kafka/EventIds.java#L14-L21)

```java
/** The id from the record header, or {@code fallbackId} for records published without one. */
public static UUID resolve(ConsumerRecord<String, String> record, UUID fallbackId) {
    Header header = record.headers().lastHeader(OutboxEventPublisher.EVENT_ID_HEADER);
    if (header != null && header.value() != null) {
        return UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
    }
    return fallbackId;
}
```

Consumer ฝั่งหลังชอบส่วนหัว หากขาดหรือไม่มีค่า ผู้เรียกจะจ่ายค่าสำรอง รายงานใช้รหัสโอนสำหรับการเสร็จสิ้นและรหัสย้อนกลับสำหรับการย้อนกลับ UUID ที่ผิดปกติจะตามเส้นทางข้อผิดพลาดแทนที่จะกลายเป็นค่าสำรองอย่างเงียบๆ

## วิธีตรวจสอบ

เปรียบเทียบ [ตัวช่วยแจ้งเตือน](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L104-L113) กับผู้เรียก การเสร็จสิ้นมีค่าสำรอง ในขณะที่คำขออีเมลไม่มีเลย รักษาส่วนหัวเหตุการณ์เดิมเมื่อเล่นซ้ำเพื่อให้ [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md) รับรู้เหตุการณ์

---

ก่อนหน้า · [การแบ่งงานด้วย Kafka Consumer Group](kafka-consumer-groups.md) · ถัดไป · [การเปลี่ยน Schema ของเหตุการณ์](event-schema-evolution.md)
