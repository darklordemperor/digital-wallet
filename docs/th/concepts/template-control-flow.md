# เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล

[English](../../en/concepts/template-control-flow.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การปรับหน้าจอและการเข้าถึง

## ทำไมแถวเดิมหายไปชั่วคราวเมื่อกดโหลดเพิ่ม?

การควบคุมการไหลในตัว Angular เลือกบล็อกใดที่มีอยู่ หน้าจอ History ให้บล็อกการโหลดมีลำดับความสำคัญเหนือบล็อกว่างและบล็อกผลลัพธ์ เมื่อคำขออยู่ในระหว่างการดำเนินการผ่าน render การเลือกนั้นจะลบรายการชั่วคราวแม้ว่าข้อมูลจะยังอยู่ใน store

```mermaid
flowchart TD
    N0["โหลดเพิ่มเติมด้วยเคอร์เซอร์"] --> N1["Reducer ตั้งค่าการโหลด"] --> N2["บล็อกการโหลดแทนที่ผลลัพธ์"] --> N3["หน้ามาถึง"] --> N4["รวมบันทึก"] --> N5["แสดงผลลัพธ์ใหม่"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.reducer.ts · L49–60](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L49-L60)

```typescript
on(HistoryActions.nextPageRequested, (state) =>
  state.nextCursor ? { ...state, loading: true, error: null } : state,
),
on(HistoryActions.pageLoaded, (state, action) => {
  if (action.userId !== state.userId || action.filtersKey !== filtersKey(state.filters)) {
    return state; // answer for another account or an older filter set
  }
  const next = { ...state, nextCursor: action.nextCursor, loading: false };
  return action.append
    ? historyAdapter.upsertMany(action.items, next)
    : historyAdapter.setAll(action.items, next);
}),
```

Reducer จะตั้งค่า loading เมื่อมี cursor มีอยู่ มันจะรักษา entities ที่มีอยู่ระหว่างการร้องขอ จากนั้นจะรวมหน้าถัดไปโดย ID ดังนั้น collection จึงสามารถมีหน้าแรกในขณะที่หน้าจอแสดงเฉพาะ placeholder

[history.component.ts · L200–215](../../../frontend/src/app/features/history/history.component.ts#L200-L215)

```typescript
<!-- Results -->
<section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
  @if (loading()) {
    <div class="p-6 space-y-3">
      <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
      <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
      <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
    </div>
  } @else if (items().length === 0) {
    <div
      class="p-10 text-center text-sm text-slate-500"
      i18n="@@history.no-transactions-match-your-filters"
    >
      No transactions match your filters.
    </div>
  } @else {
```

เทมเพลตจะตรวจสอบ loading ก่อนความยาวของ collection เมื่อ Angular เข้าถึงกิ่งนั้น มันจะทำลายมุมมองผลลัพธ์ก่อนหน้า การติดตามด้วย ID สามารถนำกลับมาใช้ใหม่องค์ประกอบภายในลูปที่ทำงานได้ แต่ไม่สามารถกู้คืน DOM nodes เก่าหลังจากที่ลูปนั้นถูกกำจัดไปแล้ว

## วิธีตรวจสอบ

ด้วยหน้าสองที่ล่าช้า ให้ตรวจสอบแถวแรกก่อน ระหว่าง และหลังคำขอ ในเบราว์เซอร์ให้ตรวจสอบโดยใช้ฟีดจำลอง โหนดเดิมจะแยกตัวที่ความกว้างที่ทดสอบทั้งสองครั้ง หลังการตอบกลับ ทั้งสองบันทึกปรากฏในแถวที่สร้างขึ้นใหม่

---

ก่อนหน้า · [ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ](responsive-history.md) · ถัดไป · [การค้นหาอัตโนมัติที่รองรับคีย์บอร์ด](combobox.md)
