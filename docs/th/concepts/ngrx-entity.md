# การจัดเก็บข้อมูลด้วย NgRx Entity

[English](../../en/concepts/ngrx-entity.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## ถ้ารายการเดียวกันอยู่ทั้งสองหน้า ระบบจะแสดงซ้ำไหม?

การชำระเงินมีตัวตนเดียวแม้จะมาถึงในสองการตอบรับ entity adapter เก็บคอลเลกชันที่จัดทำดัชนีด้วย ID และลำดับที่เรียงของ ID เพื่อแสดง

```mermaid
flowchart TD
    N0["หน้าแรก A และ B"] --> N1["เก็บ A และ B"]
    N2["หน้าสอง B และ C"] --> N3["อัปเดตหรือแทรกตาม ID"]
    N1 --> N3 --> N4["แสดง A B C ครั้งเดียว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.reducer.ts · L8–11](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L8-L11)

```typescript
/** Entities by id: a row that appears on two pages (new rows arrived in between) is stored once. */
export const historyAdapter = createEntityAdapter<TransactionEntity>({
  sortComparer: (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id.localeCompare(a.id),
});
```

Comparator เรียงลำดับ timestamp ใหม่สุดก่อนและใช้ ID เป็นตัวตัดสินเสมอ Identity ตอบว่าสองรายการแทนธุรกรรมเดียวกันหรือไม่ การเรียงลำดับตอบว่าแต่ละรายการอยู่ที่ไหน

[history.reducer.ts · L52–60](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L52-L60)

```typescript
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

Guard ปฏิเสธผลลัพธ์สำหรับบัญชีหรือตัวกรองอื่น การค้นหาใหม่แทนที่คอลเลกชันด้วย `setAll` หน้าหลังใช้ `upsertMany` ซึ่งสามารถอัปเดต B และเพิ่ม C ในการทำงานเดียวกันได้

## วิธีตรวจสอบ

จินตนาการว่าคำตอบที่สองรวม B พร้อมคำอธิบายที่อัปเดต คาดว่าสาม ID ที่ไม่ซ้ำกันและข้อมูล B ใหม่ [การใช้ ID เพื่อติดตามแถวในรายการ](list-tracking.md) อธิบายว่าทำไมการนำแถวกลับมาใช้บนหน้าจอจึงเป็นความกังวลแยกกัน

---

ก่อนหน้า · [งานเบื้องหลังด้วย NgRx Effects และ RxJS](ngrx-effects.md) · ถัดไป · [การเรนเดอร์แบบ OnPush](onpush.md)
