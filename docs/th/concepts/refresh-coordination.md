# การประสานคำขอ Refresh ระหว่างแท็บ

[English](../../en/concepts/refresh-coordination.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เซสชันในเบราว์เซอร์

## เมื่อเรียก API พร้อมกันห้าครั้ง ต้องต่ออายุ Token ห้าครั้งด้วยไหม?

แดชบอร์ดสามารถขอทรัพยากรหลายรายการพร้อมกัน คำขอทั้งหมดในแท็บเดียวใช้โทเค็นเข้าถึงเดียวกัน แท็บแยกกันมีหน่วยความจำ JavaScript แยกกันแต่แบ่งปันคุกกี้รีเฟรช ทำให้กระเป๋าเงินประสานงานในระดับสอง

```mermaid
flowchart TD
    N0["เรียก A"] --> N1["Observable ที่แบ่งปันกัน"]
    N2["เรียก B"] --> N1
    N1 --> N3["ล็อกเบราว์เซอร์"] --> N4["endpoint การรีเฟรช"]
    N5["แท็บอื่น"] --> N3
    N4 --> N6["ผลลัพธ์สำหรับผู้รับสาร"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[auth.service.ts · L124–132](../../../frontend/src/app/core/auth/auth.service.ts#L124-L132)

```typescript
refresh(): Observable<RefreshResponse> {
  this.refreshInFlight ??= from(this.withRefreshLock(() => this.requestRefresh())).pipe(
    finalize(() => {
      this.refreshInFlight = null;
    }),
    shareReplay({ bufferSize: 1, refCount: false }),
  );
  return this.refreshInFlight;
}
```

ผู้เรียกแรกสร้าง observable ที่กำลังบิน ผู้เรียกทีหลังในแท็บเดียวกันสมัครรับข้อมูลกับมัน บัฟเฟอร์ replay แบ่งปันการตอบสนอง และ finalize ล้างการอ้างอิงเพื่อให้การต่ออายุในอนาคตสามารถเริ่มต้นได้

[auth.service.ts · L169–173](../../../frontend/src/app/core/auth/auth.service.ts#L169-L173)

```typescript
/** Browsers offer locks on HTTPS and localhost only, the same places where the session cookies work. */
private withRefreshLock<T>(work: () => Promise<T>): Promise<T> {
  const locks = typeof navigator === 'undefined' ? undefined : navigator.locks;
  return locks ? (locks.request(REFRESH_LOCK, work) as Promise<T>) : work();
}
```

เมื่อ Web Locks มีอยู่ แท็บจะผลัดกันทำงานภายใต้ชื่อล็อคเดียวกัน แท็บจะจัดลำดับคำขอและเก็บโทเค็นเข้าถึงในหน่วยความจำแยกกัน หากไม่มีล็อค งานจะทำงานโดยตรง

## วิธีตรวจสอบ

ตรวจสอบ [ตัวจัดการการตอบกลับ](../../../frontend/src/app/core/auth/auth.service.ts#L148-L167) การตอบสนองที่ล่าช้าจะอัปเดตสัญญาณโทเค็นเข้าถึงก็ต่อเมื่อเซสชันปัจจุบันยังคงเป็นของผู้เริ่มต้นอยู่ ส่วนข้อผิดพลาดเครือข่ายและการรีเฟรชที่ถูกปฏิเสธก็มีผลกระทบต่างกัน

---

ก่อนหน้า · [Interceptor สำหรับการยืนยันตัวตนใน Angular](auth-interceptor.md) · ถัดไป · [การจำกัดคำขอและ HTTP 429](rate-limiting.md)
