# การกระจายข้อความด้วย Redis Pub/Sub

[English](../../en/concepts/redis.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · โครงสร้างพื้นฐานและการส่งข้อมูล

## ถ้าเบราว์เซอร์ของอรุณเชื่อมต่อกับเซิร์ฟเวอร์อีกเครื่องจะทำอย่างไร?

อินสแตนซ์แจ้งเตือนหนึ่งจัดการบันทึก Kafka ในขณะที่อีกอันอาจเป็นเจ้าของการเชื่อมต่อเบราว์เซอร์ของ Arun Redis Pub/Sub กระจายการอัปเดตสดไปยังอินสแตนซ์ที่ฟัง กล่องจดหมายที่ทนทานคือเส้นทางกู้คืนสำหรับผู้ใช้ที่ขาดการเชื่อมต่อ

```mermaid
flowchart TD
    N0["Instance A commit"] --> N1["หน้าเว็บท้องถิ่นบน A"]
    N0 --> N2["ช่องทาง Redis"] --> N3["อินสแตนซ์ B"] --> N4["หน้าเว็บท้องถิ่นบน B"]
    N2 --> N5["Instance A ละเลยเสียงสะท้อน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LiveUpdates.java · L60–70](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L60-L70)

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
void send(LiveUpdate update) {
    String data = objectMapper.writeValueAsString(update.payload());
    hub.sendToUser(update.userId(), update.name(), data);
    if (subscription == null) {
        return;
    }
    try {
        redis.convertAndSend(
                CHANNEL,
                objectMapper.writeValueAsString(new Broadcast(instanceId, update.userId(), update.name(), data)));
```

AFTER_COMMIT รับประกันว่ารายการในกล่องรับเข้าพร้อมใช้งานก่อนที่เบราว์เซอร์จะรับทราบ โดยอินสแตนซ์จะส่งข้อมูลภายในก่อน หากปิดการแพร่ข้ามอินสแตนซ์ การทำงานจะหยุดแค่นั้น

[LiveUpdates.java · L78–83](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L78-L83)

```java
private void receive(String message) {
    Broadcast broadcast = objectMapper.readValue(message, Broadcast.class);
    if (!instanceId.equals(broadcast.sender())) {
        hub.sendToUser(broadcast.userId(), broadcast.name(), broadcast.data());
    }
}
```

ข้อความที่กระจายออกไปมี ID ของ instance ผู้ส่ง เมื่อผู้ส่งได้รับข้อความของตัวเองจะข้ามไป ส่วน instance อื่นส่งต่อให้การเชื่อมต่อของผู้ใช้รายนั้นที่ตนดูแลอยู่ หาก subscriber ออฟไลน์อยู่ในขณะนั้นจะพลาดข้อความสด

## วิธีตรวจสอบ

อ่าน [LiveUpdatesTest](../../../notification-service/src/test/java/com/example/notification/adapter/in/web/LiveUpdatesTest.java) ครอบคลุมการทำงานหลายอินสแตนซ์และการทำงานแบบอินสแตนซ์เดียวโดยไม่ต้องใช้ Redis ส่วน [การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด](pubsub-recovery.md) ช่วยกู้คืนการแพร่ในอนาคต การเปิดกล่องรับเข้าใหม่จะดึงรายการที่เก็บไว้ได้แม้จะพลาดการแจ้งเตือนสด

---

ก่อนหน้า · [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md) · ถัดไป · [การส่งข้อมูลสดด้วย Server-Sent Events](sse.md)
