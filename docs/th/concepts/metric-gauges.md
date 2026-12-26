# Gauge และความสดใหม่ของข้อมูล

[English](../../en/concepts/metric-gauges.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ตัวชี้วัดและแดชบอร์ด

## ค่าศูนย์แปลว่าบัญชีถูกต้องเสมอไปไหม?

Gauge รายงานค่าที่อาจเพิ่มหรือลด Reconciliation ตรวจสอบว่ายอดเงินที่เก็บไว้ตรงกับรายการใน ledger หรือไม่ ผลลัพธ์สุดท้ายที่รายงานและเวลาที่วัดได้ตอบคำถามต่างกัน

```mermaid
flowchart TD
    N0["กระบวนการเริ่มต้น"] --> N1["ผลลัพธ์ที่ไม่ทราบ"]
    N2["การปรับสมดุลทำงาน"] --> N3["จำนวนที่ไม่ตรงกัน"]
    N2 --> N4["เวลาเสร็จสิ้น"]
    N3 --> N5["ตีความร่วมกัน"]
    N4 --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MicrometerWalletMetrics.java · L56–61](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L56-L61)

```java
// -1 until the first run, so "never ran" is distinguishable from "consistent".
this.reconciliationMismatches = new AtomicLong(-1);
this.reconciliationLastRun = new AtomicLong(0);
Gauge.builder("wallet.reconciliation.mismatch.count", reconciliationMismatches, AtomicLong::get)
        .description("Wallets whose balance differs from their ledger at the last reconciliation (-1: not run)")
        .register(registry);
```

Mismatch gauge เริ่มต้นที่ -1 ค่าพิเศษนี้แยกกระบวนการที่ยังไม่มีผลลัพธ์ กับ กระบวนการที่ตรวจสอบเสร็จแล้วและพบความคลาดเคลื่อนเป็นศูนย์ จำนวนบวกนับกระเป๋าเงินที่ได้รับผลกระทบในการตรวจสอบครั้งล่าสุด

[MicrometerWalletMetrics.java · L67–70](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L67-L70)

```java
Gauge.builder("wallet.reconciliation.last.run", reconciliationLastRun, AtomicLong::get)
        .description("Epoch seconds of the last completed reconciliation")
        .baseUnit("seconds")
        .register(registry);
```

Gauge ตัวที่สองรายงานเวลาเสร็จสิ้นในหน่วย epoch วินาที การลบจากเวลาปัจจุบันให้อายุของผลลัพธ์หลังการรันครั้งแรก กระบวนการเริ่มต้นใหม่จะรีเซ็ตการอ่านในหน่วยความจำเหล่านี้

## วิธีตรวจสอบ

เปรียบเทียบศูนย์ล่าสุด กับ ศูนย์เมื่อวาน และค่าศูนย์จากการรันครั้งล่าสุด มีเพียงตัวแรกที่เป็นหลักฐานที่สดใหม่ ติดตาม [การกระทบยอดบัญชีและ Snapshot](reconciliation.md) เพื่อดูว่างานนั้นเปรียบเทียบอะไรจริงๆ

---

ก่อนหน้า · [Counter และ DistributionSummary ใน Micrometer](micrometer.md) · ถัดไป · [การค้นหาเป้าหมายของ Prometheus](prometheus-discovery.md)
