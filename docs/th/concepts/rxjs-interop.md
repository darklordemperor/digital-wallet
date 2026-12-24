# การแปลง Observable เป็น Signal

[English](../../en/concepts/rxjs-interop.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · RxJS และสถานะแบบ Reactive

## ผลค้นหาที่ทยอยเข้ามากลายเป็นรายการในเทมเพลตได้อย่างไร?

การเติมอัตโนมัติผู้รับใช้ reactive form controls สำหรับอินพุต RxJS เพื่อประสานเวลา และ signal สำหรับสถานะล่าสุด ซึ่งรักษาการตัดสินใจเวลาไว้ในฟังก์ชันค้นหาและการตัดสินใจแสดงผลไว้ในคอมโพเนนต์

```mermaid
flowchart TD
    N0["การสอบถามและการควบคุมธนาคาร"] --> N1["สถานะการค้นหาที่สังเกตได้"] --> N2["toSignal"] --> N3["รายการที่คำนวณได้"] --> N4["รายการที่มองเห็นได้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-autocomplete.component.ts · L124–134](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L124-L134)

```typescript
protected readonly query = new FormControl('', { nonNullable: true });
protected readonly bank = new FormControl('', { nonNullable: true });

protected readonly state = toSignal(
  createRecipientSearch(
    this.query.valueChanges,
    this.bank.valueChanges.pipe(startWith('')),
    (q, b) => this.data.searchSaved(q, b),
  ),
  { initialValue: { status: 'idle' } as const },
);
```

กระแสธนาคารเริ่มต้นด้วยค่าว่างเพื่อให้ลูกค้าสามารถพิมพ์ก่อนเลือกธนาคาร สถานะ idle เริ่มต้นยังให้ค่าที่ใช้งานได้กับเทมเพลตก่อนผลลัพธ์อะซิงโครนัสใดๆ จะมาถึง

[recipient-autocomplete.component.ts · L135–144](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L135-L144)

```typescript
protected readonly items = computed(() => {
  const s = this.state();
  return s.status === 'results' ? s.items : [];
});
protected readonly active = signal(-1);
private readonly dismissed = signal(false);
protected readonly open = computed(() => this.items().length > 0 && !this.dismissed());
protected readonly activeId = computed(() =>
  this.open() && this.active() >= 0 ? this.optionId(this.active()) : null,
);
```

รายการที่คำนวณได้เปิดเผยรายการเฉพาะในสถานะผลลัพธ์ ส่วนประกอบแยกกันคำนวณว่ารายการเปิดอยู่หรือไม่และตัวเลือกใดทำงานอยู่ การคำนวณขนาดเล็กเหล่านี้อ่านสัญญาณแทนการสร้างการค้นหาเพิ่มเติม

## วิธีตรวจสอบ

เปรียบเทียบ [ประเภทสถานะ](../../../frontend/src/app/shared/recipient/recipient-search.ts#L17-L22) กับรายการที่คำนวณได้ สถานะ Idle, โหลด, ข้อผิดพลาด และว่างเปล่าทั้งหมดให้รายการศูนย์ รายการเดิมยังคงแยกแยะข้อความที่ผู้ใช้ควรเห็น

---

ก่อนหน้า · [RxJS Observable กับการค้นหาผู้รับเงิน](rxjs.md) · ถัดไป · [การยกเลิก Subscription ด้วย takeUntilDestroyed](subscription-cleanup.md)
