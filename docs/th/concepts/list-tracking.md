# การใช้ ID เพื่อติดตามแถวในรายการ

[English](../../en/concepts/list-tracking.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## เมื่อใดที่ Angular นำแถวเดิมของธุรกรรมกลับมาใช้ได้?

เบราว์เซอร์มีองค์ประกอบแถวจริงพร้อมโฟกัสและสถานะท้องถิ่นอื่นๆ Angular ต้องการวิธีที่เชื่อถือได้ในการจับคู่ข้อมูลขาเข้ากับองค์ประกอบเหล่านั้นแม้ว่าคำตอบจะสร้างวัตถุใหม่

```mermaid
flowchart TD
    N0["แถว B ในลูปที่ใช้งาน"] --> N1["จับคู่ ID B"] --> N2["นำแถว B กลับมาใช้ใหม่"]
    N3["วัตถุ B ใหม่"] --> N1
    N4["วัตถุ C ใหม่"] --> N5["สร้างแถว C"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transaction-table.component.ts · L45–49](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L45-L49)

```typescript
@for (tx of items(); track tx.id) {
  <tr class="hover:bg-slate-50/70">
    <td class="px-6 py-4 text-slate-600 whitespace-nowrap">
      {{ tx.createdAt | date: 'medium' }}
    </td>
```

ตารางเดสก์ท็อปติดตามธุรกรรมแต่ละรายการด้วย ID ของมัน หากลำดับเปลี่ยน Angular สามารถย้ายองค์ประกอบที่มีอยู่ การติดตามตามตำแหน่งจะเชื่อมโยงองค์ประกอบกับธุรกรรมใดก็ตามที่เคลื่อนที่เข้าไปในตำแหน่งนั้น

[transaction-table.component.ts · L96–98](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L96-L98)

```typescript
@for (tx of items(); track tx.id) {
  <li class="p-4 space-y-2">
    <div class="flex items-center justify-between gap-2">
```

การวางแบบกะทัดรัดทำตัวเลือกตัวตนเดียวกัน แต่ละรอบจัดการองค์ประกอบของตัวเอง การติดตามรักษาตัวตนภายในรอบและไม่จำกัดความยาวของคอลเลกชัน

## วิธีตรวจสอบ

เลือกธุรกรรมแรกในเบราว์เซอร์ Elements และบันทึกด้วย `const first = $0` ในคอนโซล ช้าคำขอถัดไปและคลิก **Load more** เมื่อ [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](template-control-flow.md) แทนที่ผลลัพธ์ `first.isConnected` กลายเป็น `false` หลังจากคำตอบ หาธุรกรรมเดิมอีกครั้ง ID ของมันอยู่รอดในร้านค้า แต่องค์ประกอบดั้งเดิมเป็นของรอบที่ Angular ลบ

---

ก่อนหน้า · [การเรนเดอร์แบบ OnPush](onpush.md) · ถัดไป · [จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL](money.md)
