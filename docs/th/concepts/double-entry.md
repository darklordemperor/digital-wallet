# การบันทึกบัญชีเดบิตและเครดิตคู่กัน

[English](../../en/concepts/double-entry.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## เราตรวจสอบได้อย่างไรว่าเงิน 70 บาทไปอยู่ที่ไหน?

สมมติว่ามะลิเริ่มต้นด้วย 100 บาท และอรุณเริ่มต้นด้วย 20 บาท หลังจากการโอนพวกเขาถือครอง 30 และ 90 บาท ตามลำดับ ผลรวมยังคงเป็น 120 บาท บัญชีแยกประเภทเพิ่มประวัติว่าทำไมยอดคงเหลือแต่ละรายการจึงเปลี่ยนแปลง

```mermaid
flowchart TD
    N0["รหัสโอน T"] --> N1["โอนเงิน 70 จาก มะลิ"] --> N2["ยอดคงเหลือมะลิ 30"]
    N0 --> N3["โอนเงิน 70 ให้ อรุณ"] --> N4["ยอดคงเหลืออรุณ 90"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LedgerPostingService.java · L90–98](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L90-L98)

```java
ledgerEntryRepository.insert(
        from.id(),
        to.id(),
        referenceType + "_OUT",
        "DEBIT",
        amount,
        updatedFrom.balance(),
        referenceType,
        referenceId);
```

รายการแรกตั้งชื่อกระเป๋าเงินต้นทาง คู่สัญญา ประเภทการออก จำนวนเงิน และยอดคงเหลือที่ตามมา ทิศทางให้จำนวนเงินมีความหมาย จำนวนเงินที่เก็บไว้เป็นบวก

[LedgerPostingService.java · L99–107](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L99-L107)

```java
ledgerEntryRepository.insert(
        to.id(),
        from.id(),
        referenceType + "_IN",
        "CREDIT",
        amount,
        updatedTo.balance(),
        referenceType,
        referenceId);
```

รายการที่สองกลับบทบาทของกระเป๋าเงินและบันทึกยอดคงเหลือของผู้รับ รหัสอ้างอิงร่วมช่วยให้ผู้ทบทวนจับคู่แถวได้ ตัวอย่างที่จับคู่นี้บรรยายการโอนระหว่างกระเป๋าเงิน การเติมเงินจำลองจะปฏิบัติตามเส้นทางบัญชีแยกประเภทที่ต่างกัน

## วิธีตรวจสอบ

สำหรับการโอนหนึ่งครั้ง ให้จับคู่ทั้งรหัสอ้างอิงและจำนวนเงิน จากนั้นตรวจสอบยอดคงเหลือแต่ละรายการ การอนุรักษ์เพียงอย่างเดียวไม่สามารถจับการโอนที่ซ้ำกันได้ เพราะการซ้ำแต่ละครั้งอาจยังมีเครดิตที่จับคู่อยู่

---

ก่อนหน้า · [ธุรกรรมในฐานข้อมูล](transactions.md) · ถัดไป · [คำขอพร้อมกันและ Race Condition](concurrency.md)
