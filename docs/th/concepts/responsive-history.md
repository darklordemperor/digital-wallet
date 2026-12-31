# ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ

[English](../../en/concepts/responsive-history.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การปรับหน้าจอและการเข้าถึง

## ประวัติธุรกรรมชุดเดียวกันแสดงบนจอแล็ปท็อปและมือถือได้อย่างไร?

ประวัติใช้ตารางสำหรับหน้าจอกว้างและรายการแนวตั้งสำหรับหน้าจอเล็ก ทั้งเทมเพลตใช้บันทึกที่เลือกเหมือนกัน การเปลี่ยนการวางแบบไม่ควรเปลี่ยนตัวกรองที่ใช้งาน กระตุ้นคำขอ API ครั้งที่สอง หรือเปลี่ยนวิธีการคำนวณเงิน

```mermaid
flowchart TD
    N0["ที่เก็บประวัติ"] --> N1["ธุรกรรมที่เลือก"]
    N1 --> N2["ตารางบนเดสก์ท็อป"]
    N1 --> N3["รายการแบบกระชับ"]
    N4["จุดตัด CSS"] --> N5["การวางแบบที่มองเห็นได้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transaction-table.component.ts · L26–32](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L26-L32)

```typescript
<!-- Desktop Table -->
<div class="hidden md:block overflow-x-auto">
  <table class="w-full text-left border-collapse">
    <thead>
      <tr class="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
        <th class="px-6 py-3 font-semibold" i18n="@@history.date">Date</th>
        <th class="px-6 py-3 font-semibold" i18n="@@history.type">Type</th>
```

ตัวห่อหุ้มตารางซ่อนอยู่ใต้จุดตัดกลาง บนหน้าจอขนาดใหญ่การตั้งค่าล้นของมันก็ช่วยให้ตารางกว้างเลื่อนภายในภูมิภาคของมันเอง วันที่และหัวเรื่องประเภทใช้เครื่องหมายแปลภาษา

[transaction-table.component.ts · L95–105](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L95-L105)

```typescript
<ul class="md:hidden divide-y divide-slate-100">
  @for (tx of items(); track tx.id) {
    <li class="p-4 space-y-2">
      <div class="flex items-center justify-between gap-2">
        <span
          [class]="
            tx.direction === 'CREDIT'
              ? 'bg-emerald-50 text-emerald-700'
              : 'bg-red-50 text-red-700'
          "
          class="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold"
```

รายการแบบกะทัดรัดซ่อนที่จุดตัดกลาง มันติดตาม ID เดียวกันกับตารางและเลือกสไตล์ป้ายจากทิศทางของรายการ ทั้งลูปสามารถมีอยู่ในเอกสารแม้ว่า CSS จะซ่อนหนึ่งไว้ องค์ประกอบที่ซ่อนอยู่ยังคงมีส่วนต่อขนาด DOM

## วิธีตรวจสอบ

เปรียบเทียบจำนวนแถวที่มองเห็นได้กับจำนวนโนดที่ตรงกันใน Elements ที่ 375 และ 1280 พิกเซลตรวจสอบธุรกรรมเดียวกันและวัดการล้นแนวนอน ติดตามแถวที่มองเห็นแยกจาก [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](template-control-flow.md)

---

ก่อนหน้า · [เมนูที่ปรับตามหน้าจอด้วย Tailwind](responsive-layout.md) · ถัดไป · [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](template-control-flow.md)
