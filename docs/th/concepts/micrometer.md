# Counter และ DistributionSummary ใน Micrometer

[English](../../en/concepts/micrometer.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ตัวชี้วัดและแดชบอร์ด

## มีการโอนสำเร็จกี่ครั้งและเป็นเงินรวมเท่าไร?

สมมติว่าลูกค้าส่ง 40 บาท แล้วลองส่งคำขอเดิมอีกครั้ง จากนั้นพยายามส่งมากกว่ายอดคงเหลือที่มีอยู่ การเรียกใช้ 3 ครั้งเกิดขึ้น มีเพียงการเรียกใช้ครั้งเดียวที่สร้างการชำระเงินใหม่ ตัวชี้วัดทางธุรกิจควรทำให้การแบ่งแยกนั้นมองเห็นได้

```mermaid
flowchart TD
    N0["การโอนครั้งแรก"] --> N1["ยืนยันธุรกรรม"] --> N2["เพิ่มจำนวนครั้งเดียว"]
    N1 --> N3["บันทึก 40 บาทครั้งเดียว"]
    N4["Replay"] --> N5["ส่งคืนผลลัพธ์ที่มีอยู่"]
    N6["เงินไม่เพียงพอ"] --> N7["เลื่อนกลับ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MicrometerWalletMetrics.java · L40–48](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L40-L48)

```java
public MicrometerWalletMetrics(MeterRegistry registry) {
    this.registry = registry;
    this.transfers = Counter.builder("wallet.transfers.completed")
            .description("Transfers committed (idempotent replays excluded)")
            .register(registry);
    this.transferAmount = DistributionSummary.builder("wallet.transfers.amount")
            .description("Committed transfer amounts")
            .baseUnit("THB")
            .register(registry);
```

หน่วยงานทะเบียนมิเตอร์เก็บตัวนับสำหรับจำนวนการโอนเงินที่เสร็จสิ้นและสรุปการแจกแจงสำหรับจำนวนเงิน การชำระเงิน 2 ครั้งของ 20 บาทและ 50 บาทผลิตจำนวน 2 และยอดรวมที่บันทึกไว้ 70 บาท ยอดรวมเป็นการวัดเชิงปฏิบัติการ งบบัญชียังคงเป็นแหล่งข้อมูลสำหรับยอดคงเหลือที่แน่นอน

[MicrometerWalletMetrics.java · L94–100](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L94-L100)

```java
@Override
public void transferCompleted(BigDecimal amount) {
    afterCommit(() -> {
        transfers.increment();
        transferAmount.record(amount.doubleValue());
    });
}
```

การเรียกกลับเพิ่มตัวนับและบันทึกตัวอย่างตัวเลขหลังจาก commit การแปลงเป็น double จำกัดอยู่ที่นี่เพื่อ telemetry การ rollback ข้ามการเรียกกลับ commit เส้นทางการเล่นซ้ำต้องหลีกเลี่ยงการรายงานการโอนเงินที่มีอยู่แล้วอีกครั้ง

## วิธีตรวจสอบ

อ่าน [การทดสอบพร้อมการเล่นและการเกินวงเงิน](../../../backend/src/test/java/com/example/wallet/WalletMetricsIntegrationTest.java#L47-L59) เปรียบเทียบตัวนับก่อนและหลังการเรียกใช้ การตรวจสอบความแตกต่างทำให้การทดสอบทนต่อการชำระเงินก่อนหน้านี้ที่บันทึกโดยทะเบียนเดียวกัน

---

ก่อนหน้า · [การตรวจงานตามเวลาและการประสาน Worker](spring-scheduling.md) · ถัดไป · [Gauge และความสดใหม่ของข้อมูล](metric-gauges.md)
