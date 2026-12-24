# การควบคุมโครงสร้างหน้าจอด้วย Directive และ Effect

[English](../../en/concepts/role-directive.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ฟอร์มและการสื่อสารระหว่าง Component

## ทำไมผู้ดูแลและลูกค้าจึงเห็นเมนูต่างกัน?

Structural directive กำหนดว่าจะสร้างเนื้อหาส่วนใดใน template แอปใช้ directive ตรวจบทบาทกับกลุ่มลิงก์ในเมนู เมื่อบทบาทของผู้ใช้เปลี่ยน ระบบจึงนำลิงก์กลุ่มเดิมออกและสร้างกลุ่มใหม่ได้โดยไม่ต้องเขียนเงื่อนไขตรวจบทบาทซ้ำทุกลิงก์

```mermaid
flowchart TD
    N0["สัญญาณบทบาท"] --> N1["ผลกระทบของคำสั่ง"]
    N2["บทบาทที่อนุญาตอินพุต"] --> N1
    N1 --> N3["Allowed"] --> N4["สร้างมุมมองแบบฝังตัวครั้งเดียว"]
    N1 --> N5["Disallowed"] --> N6["ล้างมุมมองที่มีอยู่"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app-shell.component.ts · L56–63](../../../frontend/src/app/layout/app-shell.component.ts#L56-L63)

```typescript
<!-- Desktop & Tablet Navigation (>= md) -->
<nav
  class="hidden md:flex items-center gap-1"
  aria-label="Main navigation"
  i18n-aria-label="@@app-shell.main-navigation"
>
  <ng-container *appHasRole="'ADMIN'">
    <a
```

Shell วางข้อกำหนดบทบาทลงในคอนเทนเนอร์เทมเพลต Angular จัดหาคำสั่งด้วยเทมเพลตและตำแหน่งที่มันสามารถสร้างมุมมองได้ [สาขาของลูกค้า](../../../frontend/src/app/layout/app-shell.component.ts#L105-L109) ใช้คำสั่งเดียวกัน

[has-role.directive.ts · L21–35](../../../frontend/src/app/shared/directives/has-role.directive.ts#L21-L35)

```typescript
constructor() {
  effect(() => {
    const wanted = this.appHasRole();
    const allowed: readonly UserRole[] = Array.isArray(wanted) ? wanted : [wanted as UserRole];
    const role = this.auth.role();
    const show = role !== null && allowed.includes(role);
    if (show && !this.rendered) {
      this.container.createEmbeddedView(this.template);
      this.rendered = true;
    } else if (!show && this.rendered) {
      this.container.clear();
      this.rendered = false;
    }
  });
}
```

ผลกระทบอ่านบทบาทที่อนุญาตและบทบาทปัจจุบัน มันสร้างมุมมองเฉพาะเมื่อเปลี่ยนสถานะเป็นมองเห็นได้และล้างมันเมื่อเปลี่ยนสถานะเป็นซ่อนอยู่ ธงที่เรนเดอร์หลีกเลี่ยงการสร้างมุมมองซ้ำเมื่อผลลัพธ์ยังคงเป็นจริง

## วิธีตรวจสอบ

เปรียบเทียบลิงก์ที่ซ่อนอยู่กับ [การควบคุมเส้นทางด้วย Functional Guard](route-guards.md) คำสั่งควบคุมเนื้อหาที่เรนเดอร์ Router ตัดสินใจการนำทาง และ Spring ตัดสินใจว่าคำขอที่ป้องกันได้รับการรับรองหรือไม่

---

ก่อนหน้า · [Signal Input, Output และการผูกข้อมูลสองทาง](component-bindings.md) · ถัดไป · [การส่งพารามิเตอร์ผ่าน HttpClient](http-client.md)
