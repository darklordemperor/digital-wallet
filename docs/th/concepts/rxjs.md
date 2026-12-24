# RxJS Observable กับการค้นหาผู้รับเงิน

[English](../../en/concepts/rxjs.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · RxJS และสถานะแบบ Reactive

## ระบบค้นหาได้อย่างไรโดยไม่ส่งคำขอทุกครั้งที่พิมพ์?

การค้นหาผู้รับรวมสองอินพุตที่เปลี่ยนแปลงคือข้อความและธนาคารที่เลือก RxJS แบบจำลองแต่ละอย่างเป็นสตรีมของค่าตามเวลา ตัวดำเนินการแปลงสตรีมเหล่านี้เป็นลำดับของสถานะหน้าจอขณะที่ผู้ใช้พิมพ์

```mermaid
flowchart TD
    N0["ข้อความที่พิมพ์แล้ว"] --> N1["Trim"] --> N2["รอให้หยุดชั่วคราว"] --> N3["ตัดรายการซ้ำที่อยู่ติดกันออก"] --> N4["รวมล่าสุด"]
    N5["การเลือกธนาคาร"] --> N4 --> N6["สลับไปใช้การค้นหาล่าสุด"] --> N7["สถานะการแสดงผล"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-search.ts · L43–53](../../../frontend/src/app/shared/recipient/recipient-search.ts#L43-L53)

```typescript
const query = query$.pipe(
  map((value) => value.trim()),
  debounceTime(SEARCH_DEBOUNCE_MS, scheduler),
  distinctUntilChanged(),
);
const bank = bankCode$.pipe(distinctUntilChanged());
return combineLatest([query, bank]).pipe(
  switchMap(([text, bankCode]) => {
    if (!text) {
      return of<RecipientSearchState>({ status: 'idle' });
    }
```

คำรอสำหรับ [การหยุด 300 มิลลิวินาที](../../../frontend/src/app/shared/recipient/recipient-search.ts#L24) และกดค่าที่เท่ากันติดต่อกันหลังจากตัดออก ลำดับธนาคารก็กดการซ้ำเช่นกัน เมื่อทั้งคู่ปล่อยออกมาการเปลี่ยนแปลงใด ๆ สามารถเริ่มการค้นหาได้ คำค้นหาว่างเปล่าจะคืนค่า idle

[recipient-search.ts · L54–64](../../../frontend/src/app/shared/recipient/recipient-search.ts#L54-L64)

```typescript
    return search(text, bankCode).pipe(
      map((items): RecipientSearchState =>
        items.length ? { status: 'results', items } : { status: 'empty' },
      ),
      startWith<RecipientSearchState>({ status: 'loading' }),
      catchError(() => of<RecipientSearchState>({ status: 'error' })),
    );
  }),
  startWith<RecipientSearchState>({ status: 'idle' }),
  shareReplay({ bufferSize: 1, refCount: true }),
);
```

แต่ละคำขอเริ่มต้นที่โหลดและสิ้นสุดด้วยผลลัพธ์, ว่างเปล่า หรือข้อผิดพลาด การจับข้อผิดพลาดภายใน switchMap รักษาสตรีมภายนอกพร้อมใช้งานสำหรับการค้นหาถัดไป ค่ารวมใหม่แทนที่การสมัครรับข้อมูลก่อนหน้า บัฟเฟอร์ replay แบ่งปันสถานะล่าสุดขณะสมัครรับข้อมูล

## วิธีตรวจสอบ

ลองพิมพ์สองตัวอักษรอย่างรวดเร็วแล้วเพิ่มช่องว่างท้าย ค่าที่ตัดออกไม่เปลี่ยนแปลง ตอนนี้เปลี่ยนเฉพาะธนาคาร [การทดสอบเวลา](../../../frontend/src/app/shared/recipient/recipient-search.spec.ts#L24-L75) ครอบคลุมทั้งปฏิกิริยา

---

ก่อนหน้า · [การรับมือเมื่อโหลดไฟล์หน้าเว็บไม่สำเร็จ](chunk-recovery.md) · ถัดไป · [การแปลง Observable เป็น Signal](rxjs-interop.md)
