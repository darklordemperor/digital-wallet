# การแชร์ผล HTTP ด้วย shareReplay

[English](../../en/concepts/observable-sharing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเรียกข้อมูลผ่าน HTTP ใน Angular

## แต่ละหน้าจอต้องเรียกรายชื่อธนาคารแยกกันไหม?

ตัวเลือกธนาคารมักไม่เปลี่ยนแปลงในขณะที่ลูกค้าใช้งานแอป บริการ API รักษา observable หนึ่งไว้เพื่อให้ผู้เรียกหลายรายสามารถสมัครสมาชิกผลลัพธ์เดียวกันได้ นี่คือการเพิ่มประสิทธิภาพด้าน frontend ในหน่วยความจำที่มีอายุการใช้งานต่างจาก Redis

```mermaid
flowchart TD
    N0["ผู้เรียกคนแรก"] --> N1["สร้าง observable ที่แบ่งปัน"] --> N2["รายการธนาคาร HTTP"] --> N3["เล่นผลลัพธ์ล่าสุดซ้ำ"]
    N4["ผู้เรียกทีหลัง"] --> N5["Observable ที่มีอยู่แล้ว"] --> N3
    N3 --> N6["หน้าจอการโอน"]
    N3 --> N7["หน้าใบเสร็จ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-api.service.ts · L13–22](../../../frontend/src/app/core/api/recipient-api.service.ts#L13-L22)

```typescript
export class RecipientApiService {
  private readonly http = inject(HttpClient);

  /** The bank list rarely changes: fetched once per app session and shared. */
  private banks$: Observable<Bank[]> | null = null;

  banks(): Observable<Bank[]> {
    this.banks$ ??= this.http.get<Bank[]>('/api/v1/banks').pipe(shareReplay(1));
    return this.banks$;
  }
```

การเรียกครั้งแรกสร้าง observable การสมัครสมาชิกเริ่มคำขอ observable ที่เก็บไว้และ replay buffer ช่วยให้ผู้สมัครสมาชิกทีหลังได้รับผลลัพธ์ที่สำเร็จโดยไม่ต้องเริ่มคำขอใหม่สำหรับรายการเดียวกัน การโหลดเอกสารใหม่ทั้งหมดสร้าง instance ของแอปพลิเคชันใหม่

[transfer.facade.ts · L48–50](../../../frontend/src/app/features/transfer/data-access/transfer.facade.ts#L48-L50)

```typescript
banks(): Observable<readonly BankEntity[]> {
  return this.listBanks.execute().pipe(foldOrThrow());
}
```

หน้า facade การโอนถาม use case เพื่อรับรายการ ไม่จำเป็นต้องจัดการ shared response เอง ส่วน [หน้าจอใบเสร็จ](../../../frontend/src/app/features/receipt/receipt.component.ts#L279-L288) ก็ถามธนาคารให้แสดง label ช่องทางที่มนุษย์อ่านได้

## วิธีตรวจสอบ

ตรวจสอบการเรียกใช้ /api/v1/banks ระหว่างการนำทางภายใน session ของแอปเดียว เปรียบเทียบผลลัพธ์ระยะยาวนี้กับ [การประสานคำขอ Refresh ระหว่างแท็บ](refresh-coordination.md) ที่ shared observable reference ถูกเคลียร์โดยเจตนาเมื่อการต่ออายุเสร็จสิ้น

---

ก่อนหน้า · [การส่งพารามิเตอร์ผ่าน HttpClient](http-client.md) · ถัดไป · [ลำดับการทำงานของ HTTP Interceptor](http-interceptors.md)
