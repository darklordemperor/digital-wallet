# การเรนเดอร์แบบ OnPush

[English](../../en/concepts/onpush.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## ทุกครั้งที่ผู้ใช้คลิก Angular ต้องตรวจทุกหน้าจอหรือไม่?

Angular ประเมิน template bindings เพื่อตัดสินใจว่าจะอัปเดตอะไร OnPush ช่วยให้ Angular ข้าม subtrees ของ component ที่เหมาะสมได้ หน้าจอประวัติยังคงต้องตอบสนองเมื่อข้อมูลของตัวมันเองเปลี่ยนแปลง

```mermaid
flowchart TD
    N0["สถานะประวัติเปลี่ยนแปลง"] --> N1["สัญญาณตัวเลือกเปลี่ยนแปลง"] --> N2["ประวัติถูกทำเครื่องหมายให้ตรวจสอบ"] --> N3["การผูกพันถูกประเมินค่า"]
    N4["คลิกภายในประวัติ"] --> N2
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.component.ts · L27–29](../../../frontend/src/app/features/history/history.component.ts#L27-L29)

```typescript
selector: 'app-history',
imports: [ThbCurrencyPipe, DatePipe, RouterLink, SkeletonComponent],
changeDetection: ChangeDetectionStrategy.OnPush,
```

component เลือกใช้กลยุทธ์การตรวจสอบนี้ การเปลี่ยนแปลง input เหตุการณ์ใน subtree และการเปลี่ยนแปลงใน signals ที่ template อ่านสามารถทำให้เกิดการตรวจสอบได้ OnPush ไม่ได้แช่แข็ง view

[history.facade.ts · L10–14](../../../frontend/src/app/features/history/data-access/history.facade.ts#L10-L14)

```typescript
readonly items = this.store.selectSignal(historyFeature.selectAll);
readonly loading = this.store.selectSignal(historyFeature.selectLoading);
readonly error = this.store.selectSignal(historyFeature.selectError);
readonly errorReported = this.store.selectSignal(historyFeature.selectErrorReported);
readonly hasMore = this.store.selectSignal(historyFeature.selectHasMore);
```

Facade เปิดเผยการเลือกใน store เป็น signals เมื่อ template อ่านสิ่งใด Angular สามารถติดตามการพึ่งพาอาศัยนั้นได้ การเปลี่ยนแปลงใน flag การโหลดที่เลือกสามารถอัปเดตการแสดงผลได้โดยไม่ต้องจัดการ subscription ด้วยตนเอง

## วิธีตรวจสอบ

บันทึกการเปลี่ยนแปลง filter ใน Angular DevTools เปรียบเทียบการตรวจสอบ History กับ subtrees ที่สะอาดที่ไม่เกี่ยวข้อง การตรวจสอบ component และการเปลี่ยนแปลง DOM ของเบราว์เซอร์เป็นการวัดที่แตกต่างกัน

---

ก่อนหน้า · [การจัดเก็บข้อมูลด้วย NgRx Entity](ngrx-entity.md) · ถัดไป · [การใช้ ID เพื่อติดตามแถวในรายการ](list-tracking.md)
