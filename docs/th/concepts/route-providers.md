# Dependency Injection ระดับเส้นทาง

[English](../../en/concepts/route-providers.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## ทำไมจึงลงทะเบียน Service ของผู้ดูแลไว้ในอีกไฟล์หนึ่ง?

กระเป๋าเงินมีผู้ให้บริการทั่วไปสำหรับฟีเจอร์ลูกค้าทั่วไปและคอลเลกชันแยกสำหรับปฏิบัติการหลังบ้าน การโหลดเส้นทาง admin นำการลงทะเบียนของมันเข้าสู่ต้นไม้เส้นทาง admin ซึ่งทำให้การต่อสายเฉพาะ admin อยู่ใกล้กับหน้าจอที่ต้องการ

```mermaid
flowchart TD
    N0["ผู้ให้บริการระดับราก"] --> N1["เส้นทางผู้ดูแลระบบ"] --> N2["ขอบเขตผู้ให้บริการผู้ดูแลระบบ"]
    N2 --> N3["การผูกตัวเก็บข้อมูลผู้ดูแลระบบ"]
    N2 --> N4["กรณีการใช้งานผู้ดูแลระบบ"] --> N5["ส่วนประกอบฝ่ายบริหาร"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[admin.routes.ts · L5–11](../../../frontend/src/app/admin.routes.ts#L5-L11)

```typescript
export default [
  {
    path: '',
    providers: provideAdminDomain(),
    loadComponent: () => import('./features/admin/admin.component').then((m) => m.AdminComponent),
  },
] satisfies Routes;
```

เส้นทางแบบซ้อนใช้อาร์เรย์ providers ควบคู่กับโหลดเดอร์คอมโพเนนต์ คอมโพเนนต์ภายใต้เส้นทางนี้สามารถแก้ไขบริการเหล่านั้นได้ หน้าจอลูกค้าพี่น้องไม่สามารถพึ่งพาผู้ให้บริการที่ลงทะเบียนเฉพาะด้านล่างเส้นทาง admin

[injection.admin.ts · L25–33](../../../frontend/src/app/injection.admin.ts#L25-L33)

```typescript
export function provideAdminDomain(): Provider[] {
  return [
    { provide: AdminRepository, useClass: AdminRepositoryImpl },
    useCase(ChangeDailyLimitUseCase, AdminRepository),
    useCase(ChangeWalletStatusUseCase, AdminRepository),
    useCase(DismissRiskAlertUseCase, AdminRepository),
    useCase(FreezeFromRiskAlertUseCase, AdminRepository),
    useCase(ListAdminTransactionsUseCase, AdminRepository),
    useCase(ListAdminWalletsUseCase, AdminRepository),
```

โรงงานผูก AdminRepository กับการใช้งานจริงและลงทะเบียน use cases สำหรับขีดจำกัด การเปลี่ยนแปลงสถานะ และคำเตือนความเสี่ยง โดยใช้ตัวช่วยสร้างคอนสตรัคเตอร์เดียวกับ [Dependency Injection ใน Angular](dependency-injection.md)

## วิธีตรวจสอบ

เปรียบเทียบ [การลงทะเบียนราก](../../../frontend/src/app/app.config.ts#L34-L43) กับการลงทะเบียนเส้นทาง ความกังวลเรื่องความมองเห็นของ Provider เกี่ยวข้องกับว่า Angular สามารถแก้ไขการพึ่งพาได้หรือไม่ สิทธิ์ admin ยังคงขึ้นอยู่กับ [การกำหนดสิทธิ์ตามบทบาท](rbac.md)

---

ก่อนหน้า · [การรับพารามิเตอร์จากเส้นทางเป็น Component Input](route-inputs.md) · ถัดไป · [วงจรชีวิต Component และการคืนทรัพยากร](lifecycle.md)
