# การตรวจงานตามเวลาและการประสาน Worker

[English](../../en/concepts/spring-scheduling.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · งานเบื้องหลัง

## ถ้าโปรเซสหยุดทันทีหลังการโอน Commit จะเกิดอะไรขึ้น?

สัญญาณทันทีมีประโยชน์สำหรับความเร็ว แต่เหตุการณ์ที่ทนทานอยู่แล้วอยู่ใน `PostgreSQL` การโพลปกติให้แอปพลิเคชันผู้เผยแพร่โอกาสอีกในการค้นหางานที่ยังค้างอยู่หลังจากเริ่มต้นหรือสัญญาณที่พลาดไป

```mermaid
flowchart TD
    N0["การสำรวจตามกำหนดเวลา"] --> N1["ปลุก worker"]
    N2["สัญญาณ Commit"] --> N1
    N1 --> N3["อยู่แล้วในคิว"] --> N4["นำกลับมาใช้การรันที่รออยู่"]
    N1 --> N5["คิวพร้อมใช้งาน"] --> N6["ส่งงาน drain"] --> N7["อ่านเหตุการณ์ที่รออยู่"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[KafkaConfig.java · L22–24](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L22-L24)

```java
@Configuration
@EnableScheduling
public class KafkaConfig {
```

`@EnableScheduling` เปิดใช้งานการค้นหาวิธีการกำหนดเวลาในบริบทแอปพลิเคชันนี้ ไม่เลือกอินสแตนซ์เดียวข้ามเครื่อง ทุกแบ็กเอนด์ที่ทำงานสามารถมีตัวกำหนดเวลาท้องถิ่นได้

[OutboxPump.java · L60–70](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L60-L70)

```java
@Scheduled(fixedDelayString = "${wallet.outbox.poll-delay-ms:1000}")
void poll() {
    wake();
}

/** Many commits at once need only one more run after the current one. */
private void wake() {
    if (!executor.isShutdown() && runQueued.compareAndSet(false, true)) {
        executor.execute(this::drain);
    }
}
```

ค่าหน่วงเวลาเริ่มต้นคือ 1,000 มิลลิวินาที หลังจาก poll คืนค่า วิธีการจัดคิวงานและสามารถเสร็จสิ้นก่อนที่การเผยแพร่จะเสร็จสิ้น ฟลักซ์อะตอมรวมการปลุกที่ทับซ้อนกันในขณะที่งานถูกจัดคิว ผู้ทำงานล้างค่านี้เมื่อการระบายเริ่มต้นเพื่อให้การรันอื่นสามารถจัดคิวระหว่างการรันปัจจุบัน

## วิธีตรวจสอบ

อ่าน [วงจรระบาย](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L76-L94) และเปรียบเทียบด้วย [การประสานงานระหว่าง Outbox Publisher](publisher-coordination.md) ตัวดำเนินการจัดลำดับงานทำการจัดลำดับงานท้องถิ่น ล็อกฐานข้อมูลประสานผู้เผยแพร่ข้ามอินสแตนซ์

---

ก่อนหน้า · [Callback เมื่อธุรกรรมสิ้นสุด](transaction-callbacks.md) · ถัดไป · [Counter และ DistributionSummary ใน Micrometer](micrometer.md)
