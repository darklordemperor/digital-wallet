# Reactive Forms และการกำหนดชนิดข้อมูล

[English](../../en/concepts/reactive-forms.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ฟอร์มและการสื่อสารระหว่าง Component

## Angular เก็บจำนวนเงินที่กำลังกรอกไว้ที่ไหน?

Reactive form ให้ตัวควบคุมแต่ละฟิลด์ที่มีค่าและสถานะการตรวจสอบ ส่วนต่อประสานการโอนเงินจัดกลุ่มจำนวนเงินและบันทึกไว้ด้วยกันเพราะทั้งคู่อธิบายคำสั่งเดียวกัน จำนวนเงินว่างเปล่าและบันทึกว่างเปล่ามีความหมายต่างกัน

```mermaid
flowchart TD
    N0["แบบฟอร์มโอนเงิน"] --> N1["ควบคุมจำนวนเงิน"] --> N2["Required and minimum 0.01"]
    N0 --> N3["ควบคุมหมายเหตุ"] --> N4["เลือกได้สูงสุด 255 ตัวอักษร"]
    N1 --> N5["สถานะแบบฟอร์ม"]
    N3 --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transfer.component.ts · L314–317](../../../frontend/src/app/features/transfer/transfer.component.ts#L314-L317)

```typescript
protected readonly form = this.fb.group({
  amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
  note: this.fb.nonNullable.control('', [Validators.maxLength(255)]),
});
```

จำนวนเงินเริ่มต้นเป็น null และอาจกลายเป็นตัวเลขได้ การตรวจสอบที่จำเป็นจับจำนวนเงินที่ขาดหายไปและขั้นต่ำจับค่าเป็นศูนย์หรือค่าลบ บันทึกที่ไม่เป็น null เริ่มต้นเป็นสตริงว่าง กฎความยาวยังคงใช้เมื่อมีบันทึก

[login.component.ts · L257–260](../../../frontend/src/app/features/auth/login.component.ts#L257-L260)

```typescript
protected readonly form = this.fb.nonNullable.group({
  email: ['', [Validators.required, Validators.email]],
  password: ['', [Validators.required]],
});
```

ฟอร์มเข้าสู่ระบบใช้กลุ่มแบบ non-nullable เพราะทั้งสองช่องเริ่มต้นเป็น string ช่องอีเมลตรวจทั้งการกรอกค่าและรูปแบบอีเมล FormBuilder ช่วยให้ระบุกฎเหล่านี้ข้างค่าเริ่มต้นของแต่ละช่องได้

## วิธีตรวจสอบ

เปรียบเทียบ [การตรวจแบบฟอร์มและสถานะการส่ง](form-validation.md) กับกฎจำนวนเงินโอน แบบฟอร์มท้องถิ่นที่ถูกต้องไม่สร้างเงินทุนที่เพียงพอ ผู้รับที่ถูกต้องหรือการอนุญาตจากเซิร์ฟเวอร์

---

ก่อนหน้า · [วงจรชีวิต Component และการคืนทรัพยากร](lifecycle.md) · ถัดไป · [การตรวจแบบฟอร์มและสถานะการส่ง](form-validation.md)
