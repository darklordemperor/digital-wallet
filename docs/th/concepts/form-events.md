# การเปลี่ยนค่าและกู้คืนฟอร์มโดยไม่ส่ง Event

[English](../../en/concepts/form-events.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ฟอร์มและการสื่อสารระหว่าง Component

## ทำไมแก้จำนวนเงินแล้วต้องเปลี่ยนคีย์ แต่กลับจากกล่องอีเมลแล้วยังใช้คีย์เดิม?

มะลิสามารถออกจากหน้าโอนเงินเพื่ออ่านอีเมลจำลองได้ การกู้คืนคำสั่งเดิมของเธอควรรักษาตัวตนไว้ การแก้ไขจำนวนเงินหรือบันทึกย่อจะเปลี่ยนคำสั่งและเรียกใช้คีย์ใหม่

```mermaid
flowchart TD
    N0["ผู้ใช้แก้ไข"] --> N1["แบบฟอร์มส่งการเปลี่ยนแปลง"] --> N2["ยืดอายุคีย์การชำระเงิน"]
    N3["กลับจากกล่องจดหมาย"] --> N4["แก้ไขโดยไม่มีการส่งสัญญาณ"] --> N5["กู้คืนคีย์ก่อนหน้า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transfer.component.ts · L303–310](../../../frontend/src/app/features/transfer/transfer.component.ts#L303-L310)

```typescript
constructor() {
  this.renewIdempotencyKey();
  // A different amount or note is a different transfer: it needs a new key.
  this.form.valueChanges.subscribe(() => {
    this.renewIdempotencyKey();
    this.errorMessage.set(null);
  });
}
```

ตัวสร้างให้รูปแบบคีย์เริ่มต้นและฟังการเปลี่ยนแปลงค่า การเปลี่ยนแปลงจะต่ออายุคีย์และล้างข้อผิดพลาดก่อนหน้า การเขียนแบบโปรแกรมปกติจะเข้าร่วมในสตรีมเหตุการณ์เดียวกันกับการเปลี่ยนแปลงของผู้ใช้

[transfer.component.ts · L566–578](../../../frontend/src/app/features/transfer/transfer.component.ts#L566-L578)

```typescript
private restorePending(): void {
  const pending = this.transferSession.get();
  if (!pending) {
    return;
  }
  this.recipient.set(pending.recipient);
  this.form.patchValue({ amount: pending.amount, note: pending.note }, { emitEvent: false });
  this.preview.set(pending.preview);
  this.otpInfo.set(pending.otpInfo);
  this.otpRequired.set(pending.otpRequired);
  this.idempotencyKey.set(pending.idempotencyKey);
  this.saveRecipient.set(pending.saveRecipient);
  this.nickname.set(pending.nickname);
```

เส้นทางกู้คืนจะแก้ไขจำนวนเงินและบันทึกย่อโดยตั้งค่า emitEvent เป็น false ควบคุมจะรับค่าที่บันทึกไว้โดยไม่กระตุ้นผู้ฟังการแก้ไข ตัวจัดการยังกู้คืนภาพตัวอย่าง สถานะ OTP และคีย์เดิม

## วิธีตรวจสอบ

เปรียบเทียบ [การเก็บแบบร่างโอนเงินในหน่วยความจำ](transfer-draft.md) กับ [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](idempotency.md) เหตุการณ์รูปแบบควบคุมการเลือกคีย์ของลูกค้า เซิร์ฟเวอร์ยังคงตรวจสอบรายละเอียดการชำระเงินเมื่อใช้คีย์ซ้ำ

---

ก่อนหน้า · [การตรวจแบบฟอร์มและสถานะการส่ง](form-validation.md) · ถัดไป · [การเก็บแบบร่างโอนเงินในหน่วยความจำ](transfer-draft.md)
