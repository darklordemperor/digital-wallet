# การกระจายข้อความหลัง Commit และการป้องกันข้อมูลซ้ำ

[English](../../en/concepts/pubsub-delivery.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · ข้อมูลสดและการดูแลระบบ

## ทำไมหน้าที่เปิดอยู่จึงได้รับข้อความจากเซิร์ฟเวอร์ของตัวเองเพียงครั้งเดียว?

อินสแตนซ์ที่จัดการข้อความ Kafka อาจมีเบราว์เซอร์ที่เชื่อมต่ออยู่แล้ว มันส่งภายในก่อน แล้วจึงแพร่กระจายไปยังเพื่อนร่วม Redis สามารถส่งการแพร่กระจายนั้นกลับไปยังผู้รับเริ่มต้นได้เช่นกัน รหัสผู้ส่งทำให้บริการจดจำสำเนาของตัวเอง

```mermaid
flowchart TD
    N0["ธุรกรรมในกล่องจดหมายได้รับการยืนยัน"] --> N1["อินสแตนซ์ A ส่งข้อมูลภายใน"] --> N2["ช่องทาง Redis"]
    N2 --> N3["A เห็น ID ของตัวเอง"] --> N4["ละเลยเสียงสะท้อน"]
    N2 --> N5["B เห็น ID ที่แตกต่างกัน"] --> N6["ส่งมอบไปยังหน้าเว็บท้องถิ่นสำหรับผู้ใช้คนนี้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LiveUpdates.java · L59–70](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L59-L70)

```java
/** After the commit, so that a page which reads the inbox on this signal finds the notification there. */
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

ผู้รับทำงานหลังจากธุรกรรมกล่องรับส่งข้อมูล commit เบราว์เซอร์ที่ตอบสนองต่อสัญญาณสามารถอ่านรายการที่จัดเก็บได้แล้ว การส่งภายในเกิดขึ้นแม้ Redis จะปิดการใช้งาน เมื่อมีการกำหนดการสมัครรับข้อมูล ข้อความขาออกจะรวมถึงอินสแตนซ์ผู้ส่งและผู้ใช้ที่ต้องการ

[LiveUpdates.java · L78–83](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L78-L83)

```java
private void receive(String message) {
    Broadcast broadcast = objectMapper.readValue(message, Broadcast.class);
    if (!instanceId.equals(broadcast.sender())) {
        hub.sendToUser(broadcast.userId(), broadcast.name(), broadcast.data());
    }
}
```

ผู้รับแต่ละรายเปรียบเทียบผู้ส่งกับ ID อินสแตนซ์ของตัวเอง เฉพาะเพื่อนร่วมจะส่งข้อความไปยังการเชื่อมต่อผู้ใช้ท้องถิ่นของตน สิ่งนี้ป้องกันการสะท้อนการแพร่กระจาย การประมวลผลใหม่เหตุการณ์ Kafka เป็นปัญหาแยกต่างหากที่จัดการโดย [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md)

## วิธีตรวจสอบ

อ่าน [การทดสอบสองอินสแตนซ์](../../../notification-service/src/test/java/com/example/notification/adapter/in/web/LiveUpdatesTest.java#L46-L50) คาดหวังการส่งมอบที่ B และมีการส่งเพียงครั้งเดียวที่ A การกล่าวอ้างนี้ครอบคลุมสถานการณ์การแพร่กระจายนี้ โดยไม่สัญญาว่าจะส่งมอบแบบทนทานหรือส่งครั้งเดียวพอดีไปยังเบราว์เซอร์ทุกตัว

---

ก่อนหน้า · [การจำกัดคำขอในบริการแจ้งเตือน](notification-limits.md) · ถัดไป · [การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด](pubsub-recovery.md)
