# วงจรชีวิต Bean และการหยุดระบบ

[English](../../en/concepts/bean-lifecycle.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## เมื่อปิดแอป Worker ที่ทำงานอยู่เบื้องหลังจะเป็นอย่างไร?

ตัวทำงาน outbox เป็นเจ้าของตัวดำเนินการ thread Executor Spring จัดการตัวทำงาน ดังนั้นตัวทำงานจึงสามารถปล่อยทรัพยากรนั้นเมื่อบริบทของมันปิด การปิดระบบปกติให้โอกาสงานค้างให้เสร็จ

```mermaid
flowchart TD
    N0["สร้างงาน"] --> N1["จัดสรรตัวดำเนินการ"] --> N2["ยอมรับการปลุก"] --> N3["บริบทปิด"] --> N4["หยุดรับงาน"] --> N5["รอสูงสุดสิบวินาที"]
    N5 --> N6["Finished"]
    N5 --> N7["ขอการหยุด"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OutboxPump.java · L33–44](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L33-L44)

```java
private final OutboxEventPublisher publisher;
private final boolean publishAfterCommit;
private final ExecutorService executor = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().name("outbox-pump").factory());
private final AtomicBoolean runQueued = new AtomicBoolean();

public OutboxPump(
        OutboxEventPublisher publisher,
        @Value("${wallet.outbox.publish-after-commit:true}") boolean publishAfterCommit) {
    this.publisher = publisher;
    this.publishAfterCommit = publishAfterCommit;
}
```

ตัวดำเนินการถูกสร้างเป็นฟิลด์อินสแตนซ์ ตัวสร้างรับผู้เผยแพร่และการตั้งค่าที่ค่าเริ่มต้นเป็น true สิ่งเหล่านี้ถูกสร้างใหม่ครั้งเดียวสำหรับตัวทำงานนี้ ก่อนที่งานที่กำหนดเวลาจะทำงาน

[OutboxPump.java · L98–105](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L98-L105)

```java
/** Lets the current run end; what it does not reach stays in the outbox for the next start. */
@PreDestroy
void stop() throws InterruptedException {
    executor.shutdown();
    if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
        executor.shutdownNow();
    }
}
```

Spring เรียกใช้เมธอด `@PreDestroy` ระหว่างการทำลายอย่างมีระเบียบ shutdown หยุดการส่งใหม่ หากเวลาหมด `shutdownNow` จะขอการขัดจังหวะ สิ่งนี้ไม่สามารถรับประกันว่างานทุกงานจะเสร็จหรือว่า callback ทำงานหลังจากการหยุดกระบวนการอย่างกะทันหัน

## วิธีตรวจสอบ

อ่านการทำความสะอาดใน [`OutboxPumpTest`](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxPumpTest.java) จากนั้นทำตาม [การบันทึกเหตุการณ์ด้วย Transactional Outbox](outbox.md) เพื่อดูว่าเหตุการณ์ที่ไม่ได้เผยแพร่สามารถอยู่รอดการสูญเสียตัวทำงานได้อย่างไร

---

ก่อนหน้า · [การสร้างและกำหนดค่า Spring Bean](spring-beans.md) · ถัดไป · [การผูกค่ากำหนดกับชนิดข้อมูล](spring-properties.md)
