# การยกเลิก Subscription ด้วย takeUntilDestroyed

[English](../../en/concepts/subscription-cleanup.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · RxJS และสถานะแบบ Reactive

## ถ้าผลลัพธ์กลับมาหลังออกจากหน้าไปแล้วจะเกิดอะไรขึ้น?

สตรีมของการแก้ไขของผู้ใช้สามารถมีชีวิตอยู่หลังจากงานที่เริ่มต้นเสร็จสิ้น หน้า autocomplete และ transfer ติดการสมัครเข้ากับอายุการใช้งานของ Angular หน้า transfer ยังตรวจสอบว่าผลลัพธ์ยังคงเป็นส่วนหนึ่งของความท้าทายปัจจุบัน

```mermaid
flowchart TD
    N0["สร้างคอมโพเนนต์"] --> N1["Subscribe"]
    N1 --> N2["ค่ามาถึง"] --> N3["ตรวจสอบการอ้างอิงปัจจุบัน"] --> N4["ใช้ผลลัพธ์ที่ตรงกัน"]
    N1 --> N5["คอมโพเนนต์ถูกทำลาย"] --> N6["จบการสมัครสมาชิก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-autocomplete.component.ts · L154–160](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L154-L160)

```typescript
constructor() {
  // New results: reset the highlight and show the list again.
  this.query.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
    this.active.set(-1);
    this.dismissed.set(false);
  });
}
```

แต่ละการแก้ไขรีเซ็ตรายการที่เน้นและธงการปิด การสร้างตัวดำเนินการทำงานในบริบทการฉีด ดังนั้น takeUntilDestroyed จึงสามารถรับอายุการใช้งานโดยตรง เมื่อ Angular ทำลายคอมโพเนนต์การสมัครนี้จะสิ้นสุดลง

[transfer-otp-state.ts · L117–127](../../../frontend/src/app/features/transfer/data-access/transfer-otp-state.ts#L117-L127)

```typescript
  if (!reference) {
    return;
  }
  waitForEmail(this.data, reference)
    .pipe(takeUntilDestroyed(this.destroyRef))
    .subscribe((mail) => {
      if (this.info()?.reference === reference) {
        use(mail);
      }
    });
}
```

วิธีการ transfer ส่ง DestroyRef แบบชัดเจน การออกจากหน้าจะหยุดการรับฟัง การขอรหัสอื่นขณะยังคงอยู่ในหน้าเป็นเรื่องต่างกัน การเปรียบเทียบอ้างอิงป้องกันไม่ให้ใช้อีเมลก่อนหน้าสำหรับความท้าทายปัจจุบัน

## วิธีตรวจสอบ

เปรียบเทียบการทำความสะอาดบนการทำลายกับ [RxJS Observable กับการค้นหาผู้รับเงิน](rxjs.md) หนึ่งตามอายุการใช้งานของคอมโพเนนต์ อีกอย่างสลับระหว่างคำขอในขณะที่คอมโพเนนต์นั้นยังคงทำงานอยู่

---

ก่อนหน้า · [การแปลง Observable เป็น Signal](rxjs-interop.md) · ถัดไป · [การตรวจสถานะซ้ำแบบมีขอบเขตด้วย RxJS](rxjs-polling.md)
