# งานเบื้องหลังด้วย NgRx Effects และ RxJS

[English](../../en/concepts/ngrx-effects.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Angular

## ถ้าผลการค้นหาครั้งก่อนกลับมาช้ากว่าครั้งล่าสุดจะเกิดอะไรขึ้น?

Mali เลือกการชำระเงินขาเข้าและสลับไปชำระเงินขาออกอย่างรวดเร็ว ผลลัพธ์แรกล้าสมัยแล้ว การกด Load more สองครั้งอย่างรวดเร็วมีความหมายต่างกันเพราะทั้งคู่ขอหน้าเดียวกัน

```mermaid
flowchart TD
    N0["ตัวกรอง A"] --> N1["ค้นหา A"]
    N2["ตัวกรอง B"] --> N3["ยกเลิกการสมัครสมาชิก A"] --> N4["ค้นหา B"] --> N5["แสดง B"]
    N6["โหลดเพิ่มเติม"] --> N7["ขอหน้าถัดไป"] --> N8["รวมครั้งเดียว"]
    N9["คลิกครั้งที่สองขณะยุ่ง"] --> N10["เลิกสนใจคลิกเพิ่มเติม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.effects.ts · L74–78](../../../frontend/src/app/features/history/data-access/history.effects.ts#L74-L78)

```typescript
switchMap(({ filters, userId }) =>
  fetchPage(viewFeed, filters, null, userId).pipe(
    takeUntil(actions$.pipe(ofType(SessionActions.userChanged))),
  ),
),
```

effect หน้าแรกใช้ `switchMap` การเริ่มการค้นหาใหม่จะยกเลิก subscription จาก observable เดิม เซิร์ฟเวอร์อาจยังคงทำงานที่เริ่มไว้ก่อนหน้า การเปลี่ยน session ก็ทำให้ subscription สิ้นสุดเช่นกัน

[history.effects.ts · L105–111](../../../frontend/src/app/features/history/data-access/history.effects.ts#L105-L111)

```typescript
exhaustMap(({ filters, cursor, userId }) =>
  fetchPage(viewFeed, filters, cursor, userId).pipe(
    takeUntil(
      actions$.pipe(ofType(HistoryActions.filtersChanged, SessionActions.userChanged)),
    ),
  ),
),
```

สำหรับ pagination `exhaustMap` รับคำขอแรกและละเลยการคลิกเพิ่มขณะทำงานอยู่ กรองหรือการเปลี่ยนแปลงผู้ใช้จะยุติคำขอแทนที่ตัวดำเนินการนี้ด้วยคิวอาจขอ cursor เดิมซ้ำๆ

## วิธีตรวจสอบ

อ่านกรณีคลิกเร็วและระหว่างคำขอใน [history.store.spec.ts](../../../frontend/src/app/features/history/data-access/history.store.spec.ts) ตรวจสอบว่าสร้างคำขอจำนวนเท่าใดและแถวใดอยู่รอด

---

ก่อนหน้า · [NgRx Store และ Reducer](ngrx-store.md) · ถัดไป · [การจัดเก็บข้อมูลด้วย NgRx Entity](ngrx-entity.md)
