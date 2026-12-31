# การตรวจสถานะซ้ำแบบมีขอบเขตด้วย RxJS

[English](../../en/concepts/rxjs-polling.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · RxJS และสถานะแบบ Reactive

## ทำไมรหัสใหม่ในอีเมลอาจใช้เวลาสักครู่จึงจะปรากฏ?

คำขออนุมัติการชำระเงินและอีเมลจำลองของมันมาถึงผ่านการทำงานแยกกัน กระเป๋าเงินถามกล่องจดหมายสำหรับอ้างอิงที่ตรงกันหลายครั้ง มันหยุดทันทีที่พบการตรงกันหรืองบประมาณการพยายามหมด

```mermaid
flowchart TD
    N0["Start"] --> N1["ขอข้อความล่าสุดห้าข้อความ"] --> N2["ค้นหาอ้างอิง"]
    N2 --> N3["Found"] --> N4["ส่งออกครั้งเดียวแล้วเสร็จ"]
    N2 --> N5["ขาดหรือล้มเหลว"] --> N6["จำนวนครั้งที่เหลืออยู่"]
    N6 --> N7["รอแล้วลองใหม่"] --> N1
    N6 --> N8["งบประมาณหมด"] --> N9["เสร็จสิ้นโดยไม่มีค่า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[wait-for-email.ts · L4–5](../../../frontend/src/app/shared/mock-email/wait-for-email.ts#L4-L5)

```typescript
const POLL_INTERVAL_MS = 500;
const MAX_POLLS = 40;
```

ช่วงเวลาคือครึ่งวินาทีและขีดจำกัดคือสี่สิบการสมัครรับข้อมูล นั่นให้ช่วงหยุดพักประมาณยี่สิบวินาทีกับการตอบสนองที่รวดเร็ว การเรียกเครือข่ายแต่ละครั้งเพิ่มเวลา ดังนั้นนี่ไม่ใช่กำหนดเวลาตามนาฬิกาจริง

[wait-for-email.ts · L11–23](../../../frontend/src/app/shared/mock-email/wait-for-email.ts#L11-L23)

```typescript
export function waitForEmail(
  mailbox: { mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> },
  reference: string,
): Observable<MockEmailEntity> {
  return defer(() => mailbox.mockMailbox(5)).pipe(
    // A failed attempt counts as "not there yet".
    catchError(() => of([] as readonly MockEmailEntity[])),
    map((mails) => mails.find((mail) => mail.subject.includes(reference))),
    repeat({ count: MAX_POLLS, delay: POLL_INTERVAL_MS }),
    filter((mail) => mail !== undefined),
    take(1),
  );
}
```

Defer เริ่มต้นการเรียกกล่องจดหมายใหม่สำหรับการพยายามแต่ละครั้ง การเรียกที่ล้มเหลวให้รายการว่างเปล่า Repeat กำหนดการพยายามอีกครั้งหลังจากเสร็จสิ้น ตัวกรองตัดสิ่งที่พลาดและ take(1) จบลำดับที่การตรงกันครั้งแรก

## วิธีตรวจสอบ

การเรียกกล่องจดหมายตรวจสอบเฉพาะข้อความห้าข้อความล่าสุด อีเมลตรงกันที่เก่ากว่าอาจอยู่นอกหน้าต่างนั้น อ่าน [ผู้เรียกการโอนเงิน](../../../frontend/src/app/features/transfer/data-access/transfer-otp-state.ts#L117-L127) เพื่ออ้างอิงและตรวจสอบอายุของส่วนประกอบ

---

ก่อนหน้า · [การยกเลิก Subscription ด้วย takeUntilDestroyed](subscription-cleanup.md) · ถัดไป · [การทดสอบ RxJS ด้วย Marble และเวลาจำลอง](marble-tests.md)
