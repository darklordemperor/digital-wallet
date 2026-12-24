# การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย

[English](../../en/concepts/http-errors.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · HTTP และการจัดการข้อผิดพลาด

## แอปแยกปัญหาเบราว์เซอร์ออฟไลน์ออกจากข้อผิดพลาดของเซิร์ฟเวอร์ได้อย่างไร?

การตอบกลับข้อผิดพลาดสามารถพิสูจน์ได้ว่าเซิร์ฟเวอร์ยังเข้าถึงได้ การหมดเวลา (timeout) นั้นไม่ชัดเจนเท่ากัน แวเล็ตติดตามสถานะการเชื่อมต่อแยกจากคำถามว่าควรแสดงข้อความแจ้งเตือน (toast), ช่วงพัก (cooldown) หรือข้อความในแบบฟอร์มแบบ inline หรือไม่

```mermaid
flowchart TD
    N0["ผลลัพธ์ HTTP"] --> N1["หลักฐานการเชื่อมต่อ"]
    N1 --> N2["คำตอบ HTTP"] --> N3["ทำเครื่องหมายว่าออนไลน์"]
    N1 --> N4["ความล้มเหลวของเครือข่าย"] --> N5["ทำเครื่องหมายว่าออฟไลน์"]
    N1 --> N6["Timeout"] --> N7["ทิ้งสถานะไว้เหมือนเดิม"]
    N0 --> N8["เลือกข้อเสนอแนะ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[error.interceptor.ts · L22–42](../../../frontend/src/app/core/errors/error.interceptor.ts#L22-L42)

```typescript
return next(req).pipe(
  tap((event) => {
    if (event instanceof HttpResponse) {
      connectivity.markOnline();
    }
  }),
  catchError((error: unknown) => {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0 && !isTimeout(error)) {
        connectivity.markOffline();
      } else if (error.status !== 0) {
        // Any HTTP answer proves the server is reachable; a timeout proves nothing either way.
        connectivity.markOnline();
      }
      if (!silent) {
        report(error, toasts);
      }
    }
    return throwError(() => error);
  }),
);
```

การตอบกลับที่สำเร็จทำเครื่องหมายว่าแอปออนไลน์ สถานะที่ไม่หมดเวลาเป็นศูนย์ทำเครื่องหมายว่าออฟไลน์ ส่วนข้อผิดพลาด HTTP ที่ไม่ใช่ศูนย์ยังคงบ่งชี้ถึงความสามารถในการเข้าถึง แฟล็ก silent สามารถกดการรายงานระดับโลกไว้ได้ขณะที่ข้อผิดพลาดยังคงส่งไปยังผู้เรียก

[error.interceptor.ts · L46–57](../../../frontend/src/app/core/errors/error.interceptor.ts#L46-L57)

```typescript
const info = describeHttpError(error, 'Something went wrong. Please try again.');
if (isTimeout(error)) {
  toasts.show('error', 'The server is taking too long to respond. Please try again.');
} else if (error.status === 0) {
  toasts.show('error', info.message);
} else if (error.status === 429) {
  toasts.rateLimited(info.retryAfterSeconds ?? 30);
} else if (error.status >= 500) {
  toasts.error(info);
} else if (error.status === 403 && info.code === 'FORBIDDEN') {
  toasts.error(info);
}
```

ฟังก์ชันการรายงานแยกแยะการหมดเวลา, ข้อผิดพลาดเครือข่าย, ขีดจำกัดอัตรา, ความล้มเหลวของเซิร์ฟเวอร์ และการตอบกลับที่ห้ามเฉพาะเจาะจง ขีดจำกัดอัตราจะเริ่มช่วงพักโดยใช้คำแนะนำจากเซิร์ฟเวอร์เมื่อมีอยู่ หลายข้อผิดพลาดทางธุรกิจยังคงอยู่เพื่อให้ฟีเจอร์อธิบายได้

## วิธีตรวจสอบ

อ่าน [การทดสอบ interceptor](../../../frontend/src/app/core/errors/error.interceptor.spec.ts#L36-L104) ตรวจสอบว่า 429 เริ่มช่วงพัก และว่าความล้มเหลวแบบเดียวกันไม่ก่อให้เกิดข้อความสองครั้งเมื่อฟีเจอร์นั้นจัดการด้วยตนเอง

---

ก่อนหน้า · [ลำดับการทำงานของ HTTP Interceptor](http-interceptors.md) · ถัดไป · [การแปลงข้อผิดพลาด HTTP ด้วย Either](either.md)
