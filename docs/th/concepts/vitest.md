# การทดสอบด้วย Angular TestBed และ Vitest

[English](../../en/concepts/vitest.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบบนเบราว์เซอร์และประสิทธิภาพ

## จะทดสอบหน้าประวัติโดยไม่เปิด API ได้อย่างไร?

Angular TestBed สร้างคอมโพเนนต์และกราฟการพึ่งพา Vitest รันสเปกและตรวจสอบความคาดหวัง การตั้งค่านี้เก็บประวัติจริงและผลลัพธ์ไว้พร้อมให้คำตอบ API และการรับรองตัวตนที่คาดการณ์ได้

```mermaid
flowchart TD
    N0["แสดงประวัติ"] --> N1["Facade"] --> N2["NgRx store และ effects"] --> N3["ทดสอบ API"]
    N3 --> N4["การตอบสนองที่ควบคุมได้"] --> N5["แถวที่แสดงแล้ว"]
    N3 --> N6["ตรวจสอบอาร์กิวเมนต์"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[history.component.spec.ts · L44–57](../../../frontend/src/app/features/history/history.component.spec.ts#L44-L57)

```typescript
await TestBed.configureTestingModule({
  imports: [HistoryComponent],
  providers: [
    provideRouter([]),
    {
      provide: WalletApiService,
      useValue: { getTransactionFeed, exportTransactionsCsv, downloadStatementPdf },
    },
    { provide: AuthService, useValue: { user: signal({ id: 'u-1' }) } },
    provideStore(),
    provideState(historyFeature),
    provideEffects(historyEffects, { sessionChanged }),
  ],
}).compileComponents();
```

การทดสอบนำเข้าคอมโพเนนต์แบบแยกส่วนและลงทะเบียนสถานะฟีเจอร์ แทนที่ WalletApiService และ AuthService ผ่าน providers ทำให้การทดสอบสังเกตสิ่งที่หน้าจอขอโดยไม่ต้องเริ่ม Spring Boot

[history.component.spec.ts · L91–101](../../../frontend/src/app/features/history/history.component.spec.ts#L91-L101)

```typescript
it('loads the first keyset page without filters', () => {
  render();

  expect(getTransactionFeed).toHaveBeenCalledWith({
    type: '',
    from: undefined,
    to: undefined,
    cursor: null,
    limit: 10,
  });
});
```

การแสดงผลควรขอหน้าแรกสิบรายการพร้อมตัวกรองประเภทว่างและตัวชี้ตำแหน่ง null การตรวจสอบนี้จับค่าเริ่มต้นที่ผิดแม้ว่าคำตอบการทดสอบจะแสดงแถวที่น่าเชื่อถือก็ตาม

## วิธีตรวจสอบ

จาก `frontend/` รัน `npm test -- --watch=false --include="**/history.component.spec.ts"` เปรียบเทียบ [การทดสอบร้าน](../../../frontend/src/app/features/history/data-access/history.store.spec.ts) สำหรับสถานการณ์ยกเลิกและหน้าซ้ำที่สามารถฝึกฝนได้โดยไม่ต้องแสดงผลหน้าจอ

---

ก่อนหน้า · [การทดสอบสัญญาเหตุการณ์ Kafka](event-contracts.md) · ถัดไป · [การทดสอบบนเบราว์เซอร์ด้วย Playwright](playwright.md)
