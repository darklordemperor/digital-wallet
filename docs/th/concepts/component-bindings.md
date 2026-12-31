# Signal Input, Output และการผูกข้อมูลสองทาง

[English](../../en/concepts/component-bindings.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ฟอร์มและการสื่อสารระหว่าง Component

## เมื่อผู้ใช้กดยืนยัน ส่วนใดเป็นผู้ตัดสินใจว่าจะทำอะไรต่อ?

กล่องโต้ตอบ OTP แสดงข้อมูลที่โอนหน้าให้ มันให้ลูกค้าแก้ไขรหัสและรายงานการกระทำเช่นการส่งใหม่หรือการยืนยัน ผู้ปกครองเก็บความรับผิดชอบสำหรับคำขอการชำระเงิน

```mermaid
flowchart TD
    N0["สถานะ Parent"] --> N1["สัญญาณอินพุต"] --> N2["กล่องสนทนา OTP"]
    N2 --> N3["โมเดลโค้ดที่แก้ไขได้"] --> N4["สัญญาณโค้ด Parent"]
    N2 --> N5["ยืนยันผลลัพธ์"] --> N6["Parent ส่งข้อมูล"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transfer-otp-modal.component.ts · L174–190](../../../frontend/src/app/features/transfer/ui/transfer-otp-modal.component.ts#L174-L190)

```typescript
readonly otpInfo = input<TransferOtpEntity | null>(null);
readonly errorMessage = input<string | null>(null);
readonly submitting = input(false);
readonly sendingOtp = input(false);
/** The mock email shown inline when the user asks to view it. */
readonly mail = input<MockEmailEntity | null>(null);
readonly needsCode = input(true);
/** The last attempt may or may not have moved money: the button re-sends the same request. */
readonly outcomeUnknown = input(false);

readonly otp = model('');

readonly closed = output<void>();
readonly mailToggled = output<void>();
readonly resendRequested = output<void>();
readonly codeUsed = output<string>();
readonly confirmRequested = output<void>();
```

กล่องโต้ตอบใช้ input สำหรับค่าที่ได้รับ model สำหรับรหัสที่แก้ไขได้ และ output สำหรับเหตุการณ์ รหัสที่พิมพ์ event codeUsed บรรทุกสตริง ในขณะที่ confirmRequested ประกาศเพียงว่าผู้ใช้กดปุ่ม

[transfer.component.ts · L136–150](../../../frontend/src/app/features/transfer/transfer.component.ts#L136-L150)

```typescript
<app-transfer-otp-modal
  [otpInfo]="otp.info()"
  [errorMessage]="errorMessage()"
  [submitting]="submitting()"
  [sendingOtp]="otp.sending()"
  [mail]="otp.mail()"
  [needsCode]="otp.needsCode()"
  [outcomeUnknown]="outcomeUnknown()"
  [(otp)]="otp.code"
  (closed)="otp.close()"
  (mailToggled)="otp.toggleMail()"
  (resendRequested)="requestOtp()"
  (codeUsed)="otp.use($event)"
  (confirmRequested)="confirmTransfer()"
/>
```

วงเล็บเหลี่ยมส่งค่าลงล่าง วงเล็บวงกลมรับเหตุการณ์ การผูก OTP แบบรวมให้ลูกแก้ไขอัปเดตสัญญาณแม่ แม่เลือกว่าจะปิด ขอรหัสใหม่ หรือส่งโอน

## วิธีตรวจสอบ

ติดตาม confirmRequested จาก [ปุ่ม](../../../frontend/src/app/features/transfer/ui/transfer-otp-modal.component.ts#L157) ไป confirmTransfer ในแม่ ลูกสามารถทดสอบด้วยอินพุตและคำประกาศเหตุการณ์ที่จัดเตรียมไว้โดยไม่ต้องเคลื่อนย้ายเงิน

---

ก่อนหน้า · [การเก็บแบบร่างโอนเงินในหน่วยความจำ](transfer-draft.md) · ถัดไป · [การควบคุมโครงสร้างหน้าจอด้วย Directive และ Effect](role-directive.md)
