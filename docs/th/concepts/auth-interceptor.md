# Interceptor สำหรับการยืนยันตัวตนใน Angular

[English](../../en/concepts/auth-interceptor.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เซสชันในเบราว์เซอร์

## ทำไมรีโหลดหน้าแล้วเห็นชื่อผู้ใช้ก่อนที่ API จะตอบสำเร็จ?

เบราว์เซอร์เก็บข้อมูลการแสดงผลข้ามการโหลดใหม่ในขณะที่โทเค็นการเข้าถึงอยู่ในหน่วยความจำ การกู้คืนเซสชันที่ทราบทำให้ Angular เลือกหน้าได้ คำขอที่ป้องกันครั้งแรกอาจยังต้องการข้อมูลรับรองใหม่

```mermaid
flowchart TD
    N0["Reload"] --> N1["มีข้อมูลเมตาดาต้าของเซสชัน"] --> N2["โทเค็น bearer ขาด"] --> N3["Renew"] --> N4["ส่งคำขอ bearer"]
    N5["โทเค็นที่มีอยู่"] --> N4 --> N6["HTTP 401"] --> N7["ตรวจสอบโทเค็นที่ใหม่กว่า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[auth.service.ts · L42–54](../../../frontend/src/app/core/auth/auth.service.ts#L42-L54)

```typescript
private readonly sessionSignal = signal<StoredSession | null>(this.loadSession());
private readonly accessTokenSignal = signal<string | null>(null);
private accessTokenAt = 0;
private refreshInFlight: Observable<RefreshResponse> | null = null;

private readonly signOutNoticeSignal = signal<SignOutNotice | null>(null);

readonly signOutNotice = this.signOutNoticeSignal.asReadonly();
readonly session = this.sessionSignal.asReadonly();
readonly user = computed(() => this.sessionSignal()?.user ?? null);
/** Null when signed out, and after a reload until the first refresh. */
readonly accessToken = this.accessTokenSignal.asReadonly();
readonly isAuthenticated = computed(() => this.sessionSignal() !== null);
```

สัญญาณเซสชันและสัญญาณโทเค็นการเข้าถึงแยกกัน เซสชันที่เก็บไว้สามารถมีอยู่ในขณะที่โทเค็นการเข้าถึงเป็น null สิ่งนี้ชี้แจงว่าทำไมตัวป้องกันเส้นทางจึงอนุญาตการนำทางก่อนที่แบ็กเอนด์จะยอมรับคำขอใหม่

[auth.interceptor.ts · L18–30](../../../frontend/src/app/core/interceptors/auth.interceptor.ts#L18-L30)

```typescript
const token = auth.accessToken();
if (!token) {
  // After a reload the session is known but the token is gone.
  return auth.isAuthenticated() ? renewAndSend() : next(req);
}
return send(token).pipe(
  catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse && error.status === 401 && auth.isAuthenticated())) {
      return throwError(() => error);
    }
    // Another call may have renewed the token while this one was running.
    const current = auth.accessToken();
    return current && current !== token ? send(current) : renewAndSend();
```

ตัวจัดการตัดกลางจะต่ออายุเมื่อมีข้อมูลเมตาดาต้าของเซสชันแต่ขาดโทเค็น เมื่อได้รับ 401 จะตรวจสอบว่ามีการเรียกใช้เพื่อต่ออายุแล้วหรือไม่ หากพบโทเค็นที่ใหม่กว่าจะใช้ค่าดังกล่าว ข้อผิดพลาดอื่นๆ จะส่งต่อไปยังผู้เรียก

## วิธีตรวจสอบ

อ่าน [การยกเว้นเส้นทาง auth](../../../frontend/src/app/core/interceptors/auth.interceptor.ts#L6-L16) เพื่อป้องกันไม่ให้คำขอการต่ออายุเองกระตุ้นการต่ออายุแบบซ้ำซ้อน เปรียบเทียบกับ [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](http-retries.md) ซึ่งจัดการความล้มเหลวที่แตกต่างกัน

---

ก่อนหน้า · [คุกกี้ HttpOnly และการป้องกัน CSRF](csrf.md) · ถัดไป · [การประสานคำขอ Refresh ระหว่างแท็บ](refresh-coordination.md)
