# การควบคุมเส้นทางด้วย Functional Guard

[English](../../en/concepts/route-guards.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## เมื่อเปิดลิงก์ใบเสร็จโดยยังไม่เข้าสู่ระบบ ผู้ใช้จะไปที่หน้าใด?

ตัวป้องกันทำงานระหว่างการนำทางและคืนสิทธิ์ในการดำเนินการต่อหรือต้นไม้ URL ที่อธิบายการเปลี่ยนเส้นทาง กระเป๋าเงินใช้การตัดสินใจแยกกันสำหรับการเข้าสู่ระบบ หน้าสำหรับแขก และบทบาทบัญชี การเปลี่ยนเส้นทางของเบราว์เซอร์ช่วยปรับปรุงการนำทาง เซิร์ฟเวอร์รับรองคำขออย่างอิสระ

```mermaid
flowchart TD
    N0["เส้นทางที่ป้องกัน"] --> N1["รู้จักเซสชัน"]
    N1 --> N2["ไม่ใช่"] --> N3["Login"]
    N1 --> N4["ใช่"] --> N5["ตรวจสอบบทบาทลูกข่าย"]
    N5 --> N6["Allowed"] --> N7["หน้าเพจที่ร้องขอ"]
    N5 --> N8["บทบาทที่ผิด"] --> N9["บ้านบทบาท"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[auth.guard.ts · L5–15](../../../frontend/src/app/core/guards/auth.guard.ts#L5-L15)

```typescript
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAuthenticated() ? true : router.createUrlTree(['/auth/login']);
};

export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? true : router.createUrlTree(['/dashboard']);
};
```

Shell ตรวจสอบข้อมูลเซสชัน ตัวป้องกันของ Admin จะเปลี่ยนเส้นทาง Non-admin ไปยัง Dashboard การคืนต้นไม้ URL ช่วยให้ Router จัดการการเปลี่ยนเส้นทางเป็นส่วนหนึ่งของการนำทาง

[auth.guard.ts · L17–31](../../../frontend/src/app/core/guards/auth.guard.ts#L17-L31)

```typescript
/** Customer-only routes: ADMIN accounts are monitoring-only and redirect to /admin. */
export const userOnlyGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? router.createUrlTree(['/admin']) : true;
};

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return true;
  }
  return router.createUrlTree([auth.isAdmin() ? '/admin' : '/dashboard']);
};
```

ตัวป้องกันเฉพาะลูกค้าจะเปลี่ยนเส้นทางผู้ดูแลระบบไปยังพื้นที่ของพวกเขา ตัวป้องกันแขกอนุญาตให้ผู้เยี่ยมชมที่ออกจากระบบและส่งคนที่เข้าสู่ระบบแล้วไปยังหน้าหลักที่เหมาะสม หน้าบัญชีสืบทอดการตรวจสอบของ Shell โดยไม่มีตัวป้องกันเฉพาะลูกค้า

## วิธีตรวจสอบ

อ่าน [ข้อกำหนดของ guard](../../../frontend/src/app/core/guards/auth.guard.spec.ts) และเปรียบเทียบด้วย [การกำหนดสิทธิ์ตามบทบาท](rbac.md) ตัวป้องกันสามารถเห็นข้อมูลเมตาดาต้าของเซสชันที่จดจำไว้ก่อนที่โทเค็นจะได้รับการต่ออายุ มันไม่สามารถกำหนดได้ว่าคำขอ API จะสำเร็จหรือไม่

---

ก่อนหน้า · [Lazy Loading และ Dynamic Import](lazy-loading.md) · ถัดไป · [การรับพารามิเตอร์จากเส้นทางเป็น Component Input](route-inputs.md)
