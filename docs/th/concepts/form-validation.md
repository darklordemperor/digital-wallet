# การตรวจแบบฟอร์มและสถานะการส่ง

[English](../../en/concepts/form-validation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ฟอร์มและการสื่อสารระหว่าง Component

## ทำไมช่องอีเมลที่ยังว่างจึงแสดงข้อผิดพลาดหลังผู้ใช้เริ่มกรอกฟอร์ม?

ฟิลด์สามารถไม่ถูกต้องตั้งแต่ช่วงที่รูปแบบปรากฏ การแสดงข้อผิดพลาดทุกข้อทันทีอาจทำให้ลูกค้าที่เพิ่งพิมพ์ยังไม่เสร็จเสียสมาธิ หน้าจอการเข้าสู่ระบบตรวจสอบทั้งความถูกต้องและว่าฟิลด์ถูกแตะแล้วหรือไม่

```mermaid
flowchart TD
    N0["แบบฟอร์มเข้าสู่ระบบ"] --> N1["Submit"]
    N1 --> N2["Invalid"] --> N3["ทำเครื่องหมายว่ามีการแก้ไขทั้งหมด"] --> N4["แสดงข้อความของฟิลด์"]
    N1 --> N5["Valid"] --> N6["ตั้งค่าเครื่องหมายว่ากำลังยุ่ง"] --> N7["ส่งคำขอเข้าสู่ระบบ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[login.component.ts · L161–171](../../../frontend/src/app/features/auth/login.component.ts#L161-L171)

```typescript
  id="login-email"
  type="email"
  formControlName="email"
  autocomplete="email"
  class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
/>
@if (form.controls.email.touched && form.controls.email.invalid) {
  <p class="mt-1 text-xs text-red-600" i18n="@@login.enter-a-valid-email-address">
    Enter a valid email address.
  </p>
}
```

formControlName เชื่อมต่ออินพุตกับตัวควบคุมอีเมล เทมเพลตแสดงข้อความเฉพาะเมื่อควบคุมนั้นถูกแตะและไม่ถูกต้อง ID การแปลรักษาข้อความภาษาอังกฤษและไทยให้ผูกกับเงื่อนไขเดียวกัน

[login.component.ts · L316–324](../../../frontend/src/app/features/auth/login.component.ts#L316-L324)

```typescript
protected onSubmit(): void {
  if (this.form.invalid) {
    this.form.markAllAsTouched();
    return;
  }
  this.submitting.set(true);
  this.errorMessage.set(null);

  const { email, password } = this.form.getRawValue();
```

หากฟิลด์ใดไม่ถูกต้อง ตัวจัดการจะทำเครื่องหมายทุกฟิลด์ว่าถูกแตะและออกก่อนส่งคำขอ การส่งที่ถูกต้องจะตั้งค่าเครื่องหมายยุ่ง ล้างข้อผิดพลาดก่อนหน้าและอ่านค่าปัจจุบัน

## วิธีตรวจสอบ

เปิด /auth/login และส่งแบบฟอร์มว่าง ข้อความการตรวจสอบความถูกต้องควรปรากฏขึ้นโดยไม่ต้องเรียก API เข้าสู่ระบบ ซ้ำที่ /th/auth/login เพื่อตรวจสอบ [Angular i18n และการสร้างเว็บแยกภาษา](angular-i18n.md)

---

ก่อนหน้า · [Reactive Forms และการกำหนดชนิดข้อมูล](reactive-forms.md) · ถัดไป · [การเปลี่ยนค่าและกู้คืนฟอร์มโดยไม่ส่ง Event](form-events.md)
