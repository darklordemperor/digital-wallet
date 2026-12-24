# การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด

[English](../../en/concepts/pubsub-recovery.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · ข้อมูลสดและการดูแลระบบ

## เมื่อ Subscriber กลับมาเชื่อมต่ออีกครั้ง จะเห็นข้อความใดบ้าง?

ช่องทาง Redis จะแพร่กระจายไปยังผู้รับปัจจุบัน มันไม่เก็บประวัติสำหรับอินสแตนซ์การแจ้งเตือนที่ขาดการเชื่อมต่อ กล่องรับส่งข้อมูลใน PostgreSQL ให้ลูกค้าที่กลับมาทางหนึ่งในการดูการแจ้งเตือนที่เข้ามาในช่วงช่องว่าง

```mermaid
flowchart TD
    N0["Redis ไม่พร้อมใช้งาน"] --> N1["ลูกค้าท้องถิ่นสามารถรับข้อมูลอัปเดตได้"]
    N0 --> N2["ผู้รับข้อมูลระยะไกลพลาดการอัปเดต"] --> N3["อ่านกล่องจดหมายที่บันทึกไว้"]
    N4["เชื่อมต่อแล้ว"] --> N5["รับการแพร่กระจายในอนาคต"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LiveUpdates.java · L85–100](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L85-L100)

```java
/** The first connection is tried until Redis is there. After that the container reconnects by itself. */
@Scheduled(fixedDelay = 5_000)
void subscribe() {
    if (subscription == null || subscription.isRunning()) {
        return;
    }
    try {
        subscription.start();
        log.info("Listening for live updates of other instances");
    } catch (RuntimeException ex) {
        subscription.stop();
        log.warn(
                "Cannot listen for live updates of other instances yet: {}",
                ex.getClass().getSimpleName());
    }
}
```

วิธีการกำหนดเวลาจะลองสมัครรับข้อมูลเริ่มต้นใหม่ด้วยเวลาหน่วง 5 วินาที มันข้ามงานเมื่อการสมัครรับข้อมูลถูกปิดการใช้งานหรือกำลังทำงานอยู่แล้ว หลังจากเชื่อมต่อแล้ว คอนเทนเนอร์ผู้รับ Redis จะจัดการการเชื่อมต่อใหม่ การเริ่มต้นการสมัครรับข้อมูลไม่ขอข้อความเก่า

[LiveUpdatesTest.java · L52–57](../../../notification-service/src/test/java/com/example/notification/adapter/in/web/LiveUpdatesTest.java#L52-L57)

```java
// Without Redis the pages of the instance that handled the event still get it.
pause(redis, true);
UUID other = UUID.randomUUID();
a.send(new LiveUpdate(other, "transfer-received", Map.of()));
verify(hubA).sendToUser(other, "transfer-received", "{}");
pause(redis, false);
```

การทดสอบการผสานรวมจะหยุด Redis และยืนยันว่าอินสแตนซ์การเผยแพร่ยังคงเรียกฮับท้องถิ่นของมัน [ตัวจัดการความล้มเหลวของผู้เผยแพร่](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L71-L76) บันทึกคำเตือน การคอมมิทกล่องรับก่อนหน้านี้ยังคงสมบูรณ์แม้ว่าอินสแตนซ์อื่นจะไม่ได้รับอัปเดตนี้ก็ตาม

## วิธีตรวจสอบ

เปรียบเทียบสิ่งนี้กับ [Offset และการจัดสรรพาร์ทิชันใหม่](kafka-offsets.md) กลุ่ม Kafka สามารถเริ่มทำงานใหม่ได้ที่ตำแหน่งที่บันทึกไว้ภายในช่วงการเก็บรักษา สำหรับอัปเดตแบบเรียลไทม์ของ Redis ให้ตรวจสอบกล่องรับและ [การส่งข้อมูลสดด้วย Server-Sent Events](sse.md) แยกกัน

---

ก่อนหน้า · [การกระจายข้อความหลัง Commit และการป้องกันข้อมูลซ้ำ](pubsub-delivery.md) · ถัดไป · [การเฝ้าระวังหน่วยความจำ Redis และการนำคีย์ออก](redis-monitoring.md)
