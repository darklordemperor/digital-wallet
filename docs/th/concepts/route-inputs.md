# การรับพารามิเตอร์จากเส้นทางเป็น Component Input

[English](../../en/concepts/route-inputs.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## หน้าใบเสร็จรู้ได้อย่างไรว่าต้องโหลดรายการโอนใด?

ลิงก์ใบเสร็จมีตัวระบุการโอน เส้นทางประกาศส่วนที่ชื่อว่า id Angular ส่งค่าเส้นทางนั้นไปยังอินพุตของคอมโพเนนต์ที่ตรงกันเพราะการผูกอินพุตของคอมโพเนนต์ถูกเปิดใช้งานใน [app.config.ts](../../../frontend/src/app/app.config.ts#L31-L32)

```mermaid
flowchart TD
    N0["URL ใบเสร็จรับเงิน"] --> N1["ตรงกับส่วน id"] --> N2["รับค่า id ที่จำเป็น"] --> N3["หน้าตาใบเสร็จ"] --> N4["ใบเสร็จหรือข้อผิดพลาด"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app.routes.ts · L64–69](../../../frontend/src/app/app.routes.ts#L64-L69)

```typescript
{
  path: 'transfer/receipt/:id',
  canActivate: [userOnlyGuard],
  loadComponent: () =>
    import('./features/receipt/receipt.component').then((m) => m.ReceiptComponent),
},
```

เครื่องหมายโคลอนในเส้นทางหมายถึงส่วนแปรผัน สำหรับ /transfer/receipt/abc Router จะให้สตริง abc ตัวอย่างนี้แสดงการจับคู่เท่านั้น ใบเสร็จจริงยังคงต้องการตัวระบุที่ถูกต้องและสิทธิ์ในการดู

[receipt.component.ts · L255–256](../../../frontend/src/app/features/receipt/receipt.component.ts#L255-L256)

```typescript
/** Route parameter (component input binding). */
readonly id = input.required<string>();
```

คอมโพเนนต์ประกาศอินพุตสัญญาณสตริงที่จำเป็น [รหัสเริ่มต้น](../../../frontend/src/app/features/receipt/receipt.component.ts#L279-L288) ของมันอ่านอินพุตด้วย id() ขอใบเสร็จและเตรียมรูปภาพหลังจากความสำเร็จ นอกจากนี้ยังจัดการใบเสร็จที่ไม่พร้อมใช้งาน

## วิธีตรวจสอบ

แยกการเข้าสู่ครั้งแรกออกจากการทำงานระหว่างสอง ID บนเส้นทางเดียวกัน การดึงข้อมูลปัจจุบันอยู่ภายใน ngOnInit หาก Router นำกลับมาใช้คอมโพเนนต์ การเปลี่ยนอินพุตเพียงอย่างเดียวจะไม่เรียกใช้ฮุคนั้น ตรวจสอบกรณีนี้ก่อนพึ่งพาการดึงข้อมูลใหม่อัตโนมัติ

---

ก่อนหน้า · [การควบคุมเส้นทางด้วย Functional Guard](route-guards.md) · ถัดไป · [Dependency Injection ระดับเส้นทาง](route-providers.md)
