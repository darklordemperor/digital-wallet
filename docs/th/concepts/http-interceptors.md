# ลำดับการทำงานของ HTTP Interceptor

[English](../../en/concepts/http-interceptors.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · HTTP และการจัดการข้อผิดพลาด

## ทำไมลูกค้าจึงเห็นข้อผิดพลาดเพียงครั้งเดียวหลังระบบพยายามหลายรอบ?

กระเป๋าเงินติดตั้งฟังก์ชันสามฟังก์ชันรอบการเรียก Angular HTTP คำขอเข้าสู่ระบบตามลำดับที่ลงทะเบียนไว้ คำตอบและข้อผิดพลาดเดินทางกลับผ่านตัวจัดการซ้อนกัน ลำดับของพวกมันกำหนดว่าชั้นใดสามารถกู้คืนได้ก่อนที่ข้อความจะถึงหน้าจอ

```mermaid
flowchart TD
    N0["คำขอ"] --> N1["ตัวจัดการข้อผิดพลาด"] --> N2["Authentication"] --> N3["Resilience"] --> N4["การขนส่ง HTTP"]
    N5["ความล้มเหลวของการขนส่ง"] --> N6["การตัดสินใจลองใหม่"] --> N7["การตัดสินใจยืดอายุ"] --> N8["รายงานข้อผิดพลาดสุดท้าย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app.config.ts · L34–37](../../../frontend/src/app/app.config.ts#L34-L37)

```typescript
// Order matters (outermost first): resilienceInterceptor retries each attempt with the current token,
// authInterceptor refreshes a 401, and errorInterceptor only reports what is left.
provideHttpClient(withInterceptors([errorInterceptor, authInterceptor, resilienceInterceptor])),
{ provide: ErrorHandler, useClass: GlobalErrorHandler },
```

ตัวจัดการข้อผิดพลาดอยู่ด้านนอกสุด ตัวจัดการการตรวจสอบสิทธิ์เพิ่มโทเค็นหรือต่ออายุใหม่ ตัวจัดการความยืดหยุ่นอยู่ใกล้ที่สุดกับระบบขนส่ง ดังนั้นจึงสามารถลองใหม่สำหรับความล้มเหลวชั่วคราวที่เข้าเกณฑ์ได้ก่อนที่ชั้นนอกจะเห็นมัน 401 และ 503 จะเดินตามเส้นทางต่างกัน

[auth.interceptor.ts · L23–32](../../../frontend/src/app/core/interceptors/auth.interceptor.ts#L23-L32)

```typescript
return send(token).pipe(
  catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse && error.status === 401 && auth.isAuthenticated())) {
      return throwError(() => error);
    }
    // Another call may have renewed the token while this one was running.
    const current = auth.accessToken();
    return current && current !== token ? send(current) : renewAndSend();
  }),
);
```

401 ที่ไปถึงชั้นการตรวจสอบสิทธิ์สามารถกระตุ้นการส่งอีกครั้งโดยใช้โทเค็นใหม่หรือการรีเฟรช ความล้มเหลวอื่นๆ จะแพร่กระจาย ตัวจัดการข้อผิดพลาดด้านนอกสามารถรายงานความล้มเหลวสุดท้ายได้หลังจากที่ตัวจัดการชั้นในเสร็จสิ้น

## วิธีตรวจสอบ

ติดตาม 503 พร้อม Retry-After สั้นผ่าน [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](http-retries.md) แล้วเปรียบเทียบกับ [Interceptor สำหรับการยืนยันตัวตนใน Angular](auth-interceptor.md) ส่วน [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](angular-stream-client.md) ใช้ fetch และนำไปใช้การจัดการด้วยตนเอง

---

ก่อนหน้า · [การแชร์ผล HTTP ด้วย shareReplay](observable-sharing.md) · ถัดไป · [การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย](http-errors.md)
