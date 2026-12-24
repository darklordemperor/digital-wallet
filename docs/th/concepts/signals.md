# การจัดการสถานะด้วย Angular Signals

[English](../../en/concepts/signals.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## ข้อมูลใดควรเก็บไว้เฉพาะในหน้าจอเดียว?

เมื่อ Mali เริ่มการส่งออก มีเพียงหน้าจอประวัติที่ต้องแสดงตัวบ่งชี้ความคืบหน้า สัญญาณที่เขียนบันทึกค่าที่เทมเพลตสามารถอ่านและตอบสนองได้ สัญญาณที่คำนวณได้ค่าจากสัญญาณอื่น

```mermaid
flowchart TD
    N0["การส่งออกเริ่มต้น"] --> N1["การส่งออกกลายเป็นจริง"] --> N2["ปุ่มถูกปิดใช้งาน"]
    N3["การส่งออกเสร็จสิ้น"] --> N4["การส่งออกกลายเป็นเท็จ"] --> N5["ปุ่มถูกเปิดใช้งาน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.component.ts · L410–412](../../../frontend/src/app/features/history/history.component.ts#L410-L412)

```typescript
protected readonly exporting = signal(false);
protected readonly downloadingPdf = signal(false);
protected readonly statementMonth = signal(new Date().toISOString().slice(0, 7));
```

ค่าเหล่านี้มีอายุเท่ากับอินสแตนซ์หน้าจอ การเรียก `exporting()` อ่านค่าปัจจุบัน ตัวจัดการการส่งออกเรียก `exporting.set(true)` ก่อนเริ่มและล้างเมื่อสำเร็จหรือล้มเหลว

[history.component.ts · L146–153](../../../frontend/src/app/features/history/history.component.ts#L146-L153)

```typescript
  [disabled]="exporting()"
  aria-label="Export CSV of the filtered transactions"
  i18n-aria-label="@@history.export-csv-of-the-filtered-transactions"
  class="h-10 rounded-xl border border-slate-300 bg-white px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap cursor-pointer disabled:opacity-40"
>
  @if (exporting()) {
    <ng-container i18n="@@history.exporting">Exporting…</ng-container>
  } @else {
```

เทมเพลตใช้สัญญาณเดียวสำหรับสองงาน ป้องกันการคลิกซ้ำและเปลี่ยนคำบรรยาย การเก็บสองธงสำหรับงานเหล่านี้สามารถทำให้คำบรรยายและปุ่มไม่สอดคล้องกัน

## วิธีตรวจสอบ

ติดตาม `exporting.set` ผ่านส่วนประกอบ ตรวจสอบเส้นทางความล้มเหลวและความสำเร็จด้วย การส่งออกที่ล้มเหลวควรอนุญาตการพยายามอีกครั้ง

---

ก่อนหน้า · [การแบ่งโมดูลใน Modular Monolith](modular-monolith.md) · ถัดไป · [การคำนวณค่าจาก Signals ด้วย computed](computed.md)
