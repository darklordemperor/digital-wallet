# Lazy Loading และ Dynamic Import

[English](../../en/concepts/lazy-loading.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## การเปิดหน้าประวัติทำให้โหลดหน้าผู้ดูแลทั้งหมดด้วยไหม?

ตารางเส้นทางสามารถอ้างอิงฟังก์ชันที่นำเข้าฟีเจอร์เมื่อเราเตอร์ต้องการ สิ่งนี้ทำให้เบราว์เซอร์เลื่อนการทำงานสำหรับหน้าที่ยังไม่มีการเยี่ยมชมของลูกค้า แอปใช้รูปแบบแยกสำหรับหน้าจอแต่ละหน้าจอและกลุ่มเส้นทางทั้งหมด

```mermaid
flowchart TD
    N0["ตัวเราเตอร์จับคู่เส้นทาง"] --> N1["History"] --> N2["loadComponent"] --> N3["ส่วนประกอบประวัติ"]
    N0 --> N4["Admin"] --> N5["loadChildren"] --> N6["เส้นทางของฝ่ายบริหาร"] --> N7["ส่วนประกอบฝ่ายบริหาร"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app.routes.ts · L58–69](../../../frontend/src/app/app.routes.ts#L58-L69)

```typescript
{
  path: 'history',
  canActivate: [userOnlyGuard],
  loadComponent: () =>
    import('./features/history/history.component').then((m) => m.HistoryComponent),
},
{
  path: 'transfer/receipt/:id',
  canActivate: [userOnlyGuard],
  loadComponent: () =>
    import('./features/receipt/receipt.component').then((m) => m.ReceiptComponent),
},
```

เส้นทางประวัติและใบเสร็จแต่ละเส้นทางเรียกการนำเข้าแบบไดนามิกและเลือกส่วนประกอบจากโมดูลที่ส่งกลับมา ดังนั้นจึงสามารถเปิดใบเสร็จจาก URL โดยตรงโดยไม่ต้องสร้างหน้าจอการโอนก่อน

[app.routes.ts · L81–85](../../../frontend/src/app/app.routes.ts#L81-L85)

```typescript
{
  path: 'admin',
  canActivate: [adminGuard],
  loadChildren: () => import('./admin.routes'),
},
```

การเข้าสู่ระบบ admin โหลดตารางเส้นทางอื่น ตารางนั้น [โหลดส่วนประกอบผู้ดูแลและตัวให้บริการของมัน](../../../frontend/src/app/admin.routes.ts#L5-L11) ส่วนประกอบแบบขี้เกียจยังคงใช้สถานะที่ลงทะเบียนแบบกระตือรือร้นได้ ตัวอย่างเช่น การกำหนดค่ารากลงทะเบียน History reducer และ effects

## วิธีตรวจสอบ

ตรวจสอบแผง Network ของเบราว์เซอร์ในการนำทางครั้งแรกและในการเยี่ยมชมซ้ำด้วยการแคชเปิดอยู่ การแบ่งส่วน bundle สามารถแบ่งปันการพึ่งพาระหว่างเส้นทางได้ หลีกเลี่ยงการสมมติจำนวนไฟล์ที่ดาวน์โหลดต่อหน้าคงที่

---

ก่อนหน้า · [เส้นทางซ้อนและ Router Outlet](angular-routing.md) · ถัดไป · [การควบคุมเส้นทางด้วย Functional Guard](route-guards.md)
