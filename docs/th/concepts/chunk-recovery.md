# การรับมือเมื่อโหลดไฟล์หน้าเว็บไม่สำเร็จ

[English](../../en/concepts/chunk-recovery.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · HTTP และการจัดการข้อผิดพลาด

## ถ้าแท็บเก่าขอไฟล์จากแอปเวอร์ชันก่อนจะเกิดอะไรขึ้น?

แท็บสามารถยังคงทำงานบนการก่อสร้างก่อนหน้านี้ในขณะที่การก่อสร้างใหม่ถูกติดตั้ง เปิดหน้าขี้เกียจอาจร้องขอไฟล์ที่ไม่ได้มีอยู่อีกต่อไป แอปพลิเคชันมีตัวจัดการข้อผิดพลาดทั่วโลกสำหรับความล้มเหลวในการโหลด chunk ที่รู้จักและข้อผิดพลาดที่ไม่คาดคิดอื่นๆ

```mermaid
flowchart TD
    N0["ข้อผิดพลาดที่ไม่ได้จัดการ"] --> N1["ปลดห่อสาเหตุ"]
    N1 --> N2["ความล้มเหลวของ Chunk"] --> N3["ตรวจสอบการรีโหลดช่วงพัก"]
    N3 --> N4["Allowed"] --> N5["โหลดเอกสาร"]
    N3 --> N6["รีโหลดล่าสุด"] --> N7["แสดงข้อความ"]
    N1 --> N8["จัดการความล้มเหลวของ HTTP"] --> N9["หลีกเลี่ยงการแจ้งเตือนซ้ำซ้อน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[global-error-handler.ts · L29–46](../../../frontend/src/app/core/errors/global-error-handler.ts#L29-L46)

```typescript
handleError(error: unknown): void {
  const unwrapped = unwrap(error);
  if (isChunkLoadError(unwrapped) && this.reloadOnce()) {
    return;
  }
  console.error(unwrapped);
  // HTTP failures (raw, or as a domain FailureEntity) are reported by errorInterceptor or by the caller.
  if (unwrapped instanceof HttpErrorResponse || unwrapped instanceof FailureEntity) {
    return;
  }
  this.telemetry.recordError(unwrapped, 'GlobalErrorHandler');
  this.toasts.show(
    'error',
    isChunkLoadError(unwrapped)
      ? 'A new version is available. Please reload the page.'
      : 'Something went wrong. Please reload the page if the problem continues.',
  );
}
```

ตัวจัดการพยายามกู้คืนจากข้อผิดพลาดของ chunk ที่รู้จักก่อน หากทำไม่ได้ ลูกค้าจะเห็นข้อความโหลดใหม่ ส่วนข้อผิดพลาด HTTP และ domain ที่รู้จักจะถูกส่งต่อให้ตัวจัดการเดิม ส่วนข้อผิดพลาดที่ไม่คาดคิดอื่นๆ จะได้รับข้อความทั่วไป

[global-error-handler.ts · L48–60](../../../frontend/src/app/core/errors/global-error-handler.ts#L48-L60)

```typescript
private reloadOnce(): boolean {
  const win = this.document.defaultView;
  if (!win) {
    return false;
  }
  const last = Number(win.sessionStorage.getItem(CHUNK_RELOAD_KEY) ?? 0);
  if (Date.now() - last < CHUNK_RELOAD_COOLDOWN_MS) {
    return false; // already reloaded recently: do not loop
  }
  win.sessionStorage.setItem(CHUNK_RELOAD_KEY, String(Date.now()));
  win.location.reload();
  return true;
}
```

ตัวจัดการบันทึกเวลาประทับใน session storage ก่อนเรียกโหลดใหม่ หากเกิดข้อผิดพลาดครั้งที่สองในช่วงรอเย็น จะไม่สามารถโหลดใหม่ได้ทันที การโหลดใหม่ทั้งหมดยังรีเซ็ตสถานะของส่วนประกอบชั่วคราวด้วย

## วิธีตรวจสอบ

เปรียบเทียบ [Lazy Loading และ Dynamic Import](lazy-loading.md) กับ [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](spa-routing.md) ไฟล์สคริปต์ที่หายไปควรสร้าง 404 จริง เส้นทางกู้คืนนี้ขึ้นอยู่กับว่าข้อผิดพลาดไปถึงตัวจัดการที่ลงทะเบียนและตรงกับเงื่อนไขตรวจสอบ chunk-error หรือไม่

---

ก่อนหน้า · [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](angular-stream-client.md) · ถัดไป · [RxJS Observable กับการค้นหาผู้รับเงิน](rxjs.md)
