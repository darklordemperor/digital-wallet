# เส้นทางซ้อนและ Router Outlet

[English](../../en/concepts/angular-routing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## ทำไมเมนูยังอยู่เมื่อมะลิเปลี่ยนจากแดชบอร์ดไปหน้าประวัติ?

ตัวจัดการเส้นทางจับคู่ URL กับต้นไม้ของคอมโพเนนต์ จุดส่งออกหลักสามารถแสดงเปลือกแอปพลิเคชันได้ เปลือกประกอบด้วยจุดส่งออกที่สองที่ฟีเจอร์ที่เลือกปรากฏขึ้น การเข้าสู่ระบบและการลงทะเบียนใช้สาขาที่ต่างกัน

```mermaid
flowchart TD
    N0["ปากทางออกหลัก"] --> N1["สาขาการตรวจสอบสิทธิ์"] --> N2["เข้าสู่ระบบหรือลงทะเบียน"]
    N0 --> N3["Shell ที่ลงชื่อเข้าใช้แล้ว"] --> N4["ปากทางออกลูก"]
    N4 --> N5["แดชบอร์ด"]
    N4 --> N6["History"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app.routes.ts · L41–51](../../../frontend/src/app/app.routes.ts#L41-L51)

```typescript
{
  path: '',
  component: AppShellComponent,
  canActivate: [authGuard],
  children: [
    {
      path: 'dashboard',
      canActivate: [userOnlyGuard],
      loadComponent: () =>
        import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
    },
```

เส้นทางว่างของพ่อแม่เพิ่มส่วนเพิ่ม URL ไม่ได้ จัดหา AppShellComponent และต้องการตัวรักษาการตรวจสอบการเข้าสู่ระบบ ลูกของ dashboard มีการตรวจสอบบทบาทของตัวเอง [สาขา authentication](../../../frontend/src/app/app.routes.ts#L17-L39) ตั้งอยู่ภายนอกเปลือกนี้

[app-shell.component.ts · L227–231](../../../frontend/src/app/layout/app-shell.component.ts#L227-L231)

```typescript
<main class="flex-1 pb-24 md:pb-10">
  <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-6 lg:py-8">
    <router-outlet />
  </div>
</main>
```

จุดส่งออกของลูกตั้งอยู่ภายในพื้นที่หลักที่แบ่งปันกัน Angular สามารถปล่อยส่วนหัวและการนำทางโดยรอบไว้ที่เดิมขณะสลับลูก [route สุดท้าย](../../../frontend/src/app/app.routes.ts#L81-L90) จัดการกับ URL ของลูกที่ว่างและเส้นทางที่ไม่ตรงกัน

## วิธีตรวจสอบ

เปรียบเทียบ /history และ /auth/login ใน [รายการ route](../../../frontend/src/app/app.routes.ts) การเข้าโดยตรงต้องไปถึง Angular ผ่าน [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](spa-routing.md) ก่อน การเข้าถึงเซิร์ฟเวอร์ 404 ก่อนที่ Angular จะโหลดเป็นปัญหาที่ต่างจากการเปลี่ยนเส้นทางของตัวรักษา

---

ก่อนหน้า · [Standalone Component และการเริ่ม Angular](angular-bootstrap.md) · ถัดไป · [Lazy Loading และ Dynamic Import](lazy-loading.md)
