# NgRx Store และ Reducer

[English](../../en/concepts/ngrx-store.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## หน้าประวัติจำเงื่อนไขการค้นหาได้อย่างไร?

รายการแถว ตัวกรอง สถานะการโหลด และตัวระบุหน้าถัดไปต้องสอดคล้องกัน NgRx เก็บค่าที่เกี่ยวข้องเหล่านี้ไว้ในสถานะฟีเจอร์เดียว Reducer อธิบายว่า action เปลี่ยนแปลงสถานะนั้นอย่างไร

```mermaid
flowchart TD
    N0["หน้าประวัติ"] --> N1["หน้าตาส่งคำสั่งปฏิบัติการ"] --> N2["Reducer"] --> N3["สถานะประวัติ"] --> N4["Selector"] --> N0
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.facade.ts · L10–22](../../../frontend/src/app/features/history/data-access/history.facade.ts#L10-L22)

```typescript
readonly items = this.store.selectSignal(historyFeature.selectAll);
readonly loading = this.store.selectSignal(historyFeature.selectLoading);
readonly error = this.store.selectSignal(historyFeature.selectError);
readonly errorReported = this.store.selectSignal(historyFeature.selectErrorReported);
readonly hasMore = this.store.selectSignal(historyFeature.selectHasMore);

setFilters(filters: HistoryFilters): void {
  this.store.dispatch(HistoryActions.filtersChanged({ filters }));
}

loadMore(): void {
  this.store.dispatch(HistoryActions.nextPageRequested());
}
```

Facade ให้คำสั่งเช่น `setFilters` และเปิดเผย selectors เป็นสัญญาณ Component สามารถขอหน้าถัดไปโดยไม่ต้องรู้ว่าตัวชี้ถูกเก็บไว้ที่ไหน

[history.reducer.ts · L38–43](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L38-L43)

```typescript
on(SessionActions.userChanged, (state, { userId }) =>
  userId === state.userId ? state : { ...initialHistoryState, userId },
),
on(HistoryActions.filtersChanged, (state, { filters }) =>
  historyAdapter.removeAll({ ...state, filters, nextCursor: null, loading: true, error: null }),
),
```

การเปลี่ยนบัญชีจะรีเซ็ตคอลเลกชันเมื่อ User ID เปลี่ยน การเปลี่ยนตัวกรองจะล้างแถวและตัวชี้เก่าพร้อมกัน มิฉะนั้นคำขอสำหรับหน้าถัดไปอาจต่อจากผลการค้นหาครั้งก่อน

## วิธีตรวจสอบ

เริ่มจากรายการที่มีข้อมูลแล้วเปลี่ยนตัวกรอง ก่อนที่ผลตอบกลับใหม่จะมาถึง reducer ควรล้างรายการเดิม ตั้ง cursor เป็น null และเปิดสถานะ loading แล้ว

---

ก่อนหน้า · [การคำนวณค่าจาก Signals ด้วย computed](computed.md) · ถัดไป · [งานเบื้องหลังด้วย NgRx Effects และ RxJS](ngrx-effects.md)
