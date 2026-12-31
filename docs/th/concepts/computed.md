# การคำนวณค่าจาก Signals ด้วย computed

[English](../../en/concepts/computed.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## ทำไมแบบฟอร์มโอนเงินจึงแสดงเฉพาะผู้รับผ่านบัญชีธนาคาร?

รายการที่บันทึกอาจมีประเภทผู้รับหลายประเภท หน้าจอต้องการมุมมองเฉพาะธนาคาร การรักษารายการที่เขียนได้สองรายการจะต้องซิงโครไนซ์หลังจากโหลดหรือแก้ไขทุกครั้ง

```mermaid
flowchart TD
    N0["ผู้รับที่บันทึกไว้"] --> N1["อ่านสัญญาณที่บันทึกไว้"] --> N2["กรอง BANK_ACCOUNT"] --> N3["ผู้รับธนาคาร"]
    N4["รายการที่บันทึกมีการเปลี่ยนแปลง"] --> N5["คำนวณใหม่ในการอ่านถัดไป"] --> N3
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transfer-form.component.ts · L146–148](../../../frontend/src/app/features/transfer/ui/transfer-form.component.ts#L146-L148)

```typescript
protected readonly savedBankRecipients = computed(() =>
  this.saved().filter((s) => s.type === 'BANK_ACCOUNT'),
);
```

ฟังก์ชันเรียกกลับอ่าน `saved()` ดังนั้น Angular จึงติดตามสัญญาณนั้นเป็นความจำเป็น ในการอ่านถัดไปหลังจากมีการเปลี่ยนแปลงตัวกรองจะทำงานอีกครั้ง การอ่านถัดไปใช้ผลลัพธ์เดิมจนกว่าความจำเป็นจะเปลี่ยนแปลง

[transfer.component.ts · L174–180](../../../frontend/src/app/features/transfer/transfer.component.ts#L174-L180)

```typescript
protected readonly lookingUp = signal(false);
protected readonly submitting = signal(false);
protected readonly errorMessage = signal<string | null>(null);
/** The last attempt may or may not have moved money (connection lost). Re-sending the same key settles it. */
protected readonly outcomeUnknown = signal(false);
protected readonly saveRecipient = signal(false);
protected readonly nickname = signal('');
```

ธงการส่งหรือการแก้ไขชื่อเล่นไม่ปรากฏในนิพจน์ที่คำนวณ การอัปเดตค่าใดค่าหนึ่งเพียงอย่างเดียวไม่ได้ทำให้รายการธนาคารเป็นโมฆะ รายการที่บันทึกยังคงเป็นอินพุตที่เป็นทางการ

## วิธีตรวจสอบ

ค้นหาในคอมโพเนนต์สำหรับ `savedBankRecipients` และ `saved.set` หากตัวกรองในอนาคตควรตอบสนองต่อคำค้นหา นิพจน์ที่คำนวณต้องอ่านคำนั้นเป็นสัญญาณด้วย

---

ก่อนหน้า · [การจัดการสถานะด้วย Angular Signals](signals.md) · ถัดไป · [NgRx Store และ Reducer](ngrx-store.md)
