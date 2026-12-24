# การทดสอบ RxJS ด้วย Marble และเวลาจำลอง

[English](../../en/concepts/marble-tests.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · RxJS และสถานะแบบ Reactive

## จะทดสอบการหน่วง 300 มิลลิวินาทีโดยไม่ต้องรอเวลาจริงได้อย่างไร?

การค้นหาผู้รับยอมรับ scheduler การทดสอบของมันสามารถย้ายนาฬิกาเสมือนผ่านแป้นพิมพ์หลายครั้งและคำตอบที่ล่าช้า ตัวอักษรแทนค่าบนเส้นเวลา สิ่งนี้ทำให้ลำดับของสถานะ UI เป็นส่วนหนึ่งของการตรวจสอบ

```mermaid
flowchart TD
    N0["การกดคีย์เสมือน"] --> N1["ย้ายนาฬิกาจำลองไปข้างหน้า"] --> N2["Debounce หมดอายุ"] --> N3["คำตอบปลอม"] --> N4["เปรียบเทียบไทม์ไลน์สถานะที่คาดหวัง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-search.spec.ts · L9–22](../../../frontend/src/app/shared/recipient/recipient-search.spec.ts#L9-L22)

```typescript
describe('createRecipientSearch (marbles)', () => {
  let scheduler: TestScheduler;
  beforeEach(() => {
    scheduler = new TestScheduler((actual, expected) => expect(actual).toEqual(expected));
  });

  const states = {
    i: { status: 'idle' } as RecipientSearchState,
    l: { status: 'loading' } as RecipientSearchState,
    m: { status: 'results', items: [mom] } as RecipientSearchState,
    x: { status: 'results', items: [max] } as RecipientSearchState,
    e: { status: 'error' } as RecipientSearchState,
    n: { status: 'empty' } as RecipientSearchState,
  };
```

TestScheduler เปรียบเทียบการแจ้งเตือนที่ส่งออกมา กับ การแจ้งเตือนที่คาดหวัง ฉลากสั้นๆ แสดงสถานะ idle, loading, results, error และ empty การอ่านพจนานุกรมนี้ก่อนทำให้การเขียนนิพจน์เวลาเข้าใจง่ายขึ้น

[recipient-search.spec.ts · L24–39](../../../frontend/src/app/shared/recipient/recipient-search.spec.ts#L24-L39)

```typescript
it('searches once after typing pauses and ignores the same text again', () => {
  scheduler.run(({ cold, hot, expectObservable }) => {
    // "m", "mo" quickly, pause; then "mo " (same after trim)
    const query = hot('a 50ms b 400ms c', { a: 'm', b: 'mo', c: 'mo ' });
    const bank = cold('z', { z: '' });
    const calls: string[] = [];
    const search = (q: string): Observable<SavedRecipient[]> => {
      calls.push(q);
      return cold('10ms r|', { r: [mom] });
    };
    const result = createRecipientSearch(query, bank, search, scheduler);
    expectObservable(result, '^ 900ms !').toBe('i 350ms l 9ms m', states);
    scheduler.flush();
    expect(calls).toEqual(['mo']);
  });
});
```

hot input จ่ายค่า m, mo และ mo ในภายหลังที่มีช่องว่างท้าย Cold response เริ่มต้นเมื่อ search subscribe ลำดับที่คาดหวังตรวจสอบว่า loading และ results เกิดขึ้นเมื่อใด การตรวจสอบสุดท้ายตรวจสอบว่า search ถูกเรียกเพียงครั้งเดียว

## วิธีตรวจสอบ

เปรียบเทียบ [ฟังก์ชันค้นหา](../../../frontend/src/app/shared/recipient/recipient-search.ts#L39-L46) กับ test การฉีด scheduler ทำให้ production ใช้ timer ปกติ และ test ควบคุมเวลา ช่วง debounce ที่เปลี่ยนควรกระตุ้นให้ทบทวนทั้งเวลาและจำนวนคำขอ

---

ก่อนหน้า · [การตรวจสถานะซ้ำแบบมีขอบเขตด้วย RxJS](rxjs-polling.md) · ถัดไป · [NgRx DevTools และการปกปิดข้อมูลใน State](ngrx-devtools.md)
