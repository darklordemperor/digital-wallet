# ลำดับเหตุการณ์ข้าม Topic

[English](../../en/concepts/event-ordering.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## เมื่อข้อมูลการโอนและการกลับรายการถึงระบบรายงานคนละเวลาจะเกิดอะไรขึ้น?

Kafka รักษาลำดับของบันทึกภายในพาร์ติชัน การเสร็จสิ้นและการย้อนกลับใช้หัวข้อแยกกัน ดังนั้นโค้ดรายงานจึงไม่สามารถพึ่งพาลำดับการส่งเพียงชุดเดียวระหว่างพวกมัน วันที่ในเหตุการณ์มีความสำคัญแม้ว่ากระบวนการจะเกิดขึ้นหลายวันต่อมา

```mermaid
flowchart TD
    N0["เหตุการณ์ที่เสร็จสิ้น"] --> N1["ใช้วันที่เสร็จสิ้น"] --> N2["เพิ่มจำนวนเงินลงในวัน UTC เดิม"]
    N3["เหตุการณ์การย้อนกลับ"] --> N4["ใช้วันที่โอนเดิม"] --> N5["ลบจำนวนเงินออกจากวัน UTC เดิม"]
    N2 --> N6["สรุปประจำวัน"]
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[DailySummaryConsumer.java · L47–53](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L47-L53)

```java
    LocalDate summaryDate = event.occurredAt().atOffset(ZoneOffset.UTC).toLocalDate();
    inLockOrder(
            event.fromWalletId(),
            () -> dailySummaryRepository.recordTransferOut(event.fromWalletId(), summaryDate, event.amount()),
            event.toWalletId(),
            () -> dailySummaryRepository.recordTransferIn(event.toWalletId(), summaryDate, event.amount()));
}
```

การชำระเงินก่อนเที่ยงคืน UTC นั้นเป็นของวันนั้น แม้ Consumer จะทำงานหลังเที่ยงคืน สาขาการเสร็จสิ้นเพิ่มจำนวนไปยังยอดรวมขาออกและขาเข้า มันจัดลำดับการอัปเดตฐานข้อมูลสองครั้งตาม ID กระเป๋า

[DailySummaryConsumer.java · L65–72](../../../backend/src/main/java/com/example/wallet/reporting/adapter/in/kafka/DailySummaryConsumer.java#L65-L72)

```java
    LocalDate summaryDate =
            event.originalTransferAt().atOffset(ZoneOffset.UTC).toLocalDate();
    inLockOrder(
            event.fromWalletId(),
            () -> dailySummaryRepository.subtractTransferOut(event.fromWalletId(), summaryDate, event.amount()),
            event.toWalletId(),
            () -> dailySummaryRepository.subtractTransferIn(event.toWalletId(), summaryDate, event.amount()));
}
```

การย้อนกลับหักจำนวนเงินโดยใช้เวลาประทับการโอนดั้งเดิม การจัดเรียงการอัปเดตฐานข้อมูลช่วยให้ผู้เขียนที่แข่งขันกันได้รับล็อกอย่างสม่ำเสมอ มันไม่สามารถกำหนดว่าผู้ฟังอ่านหัวข้อ Kafka ตัวไหนก่อน

## วิธีตรวจสอบ

ติดตามการชำระเงินในวันจันทร์และการย้อนกลับในวันอังคาร ทั้งคู่กำหนดเป้าหมายสรุปรายวันของเดือน ตรวจสอบ [การใช้ UPSERT กับยอดสรุปรายวัน](upserts.md) และยืนยันว่าเหตุการณ์ทั้งสองได้รับการประมวลผลก่อนไว้วางใจยอดรวมขั้นกลาง บันทึกบัญชีการชำระเงินเป็นอำนาจ

---

ก่อนหน้า · [การเปลี่ยน Schema ของเหตุการณ์](event-schema-evolution.md) · ถัดไป · [การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน](at-least-once.md)
