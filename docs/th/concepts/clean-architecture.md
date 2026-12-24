# Clean Architecture กับการโอนเงิน

[English](../../en/concepts/clean-architecture.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · สถาปัตยกรรม

## เมื่อกดปุ่มโอนเงิน ระบบทำอะไรต่อบ้าง?

หน้ายืนยันรู้ว่ามะลิอนุมัติการโอนรายการไหน แต่ไม่จำเป็นต้องรู้ว่า HTTP endpoint รับรหัสใช้ครั้งเดียวในรูปแบบใดเมื่อรายการนั้นต้องใช้รหัสนี้ ทีมจึงแยกรายละเอียดการส่งข้อมูลไว้หลัง interface ของ repository

```mermaid
flowchart TD
    N0["หน้าจอการโอน"] --> N1["TransferFacade"] --> N2["SendTransferUseCase"] --> N3["TransferRepository"]
    N3 --> N4["TransferRepositoryImpl"] --> N5["WalletApiService"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[send-transfer.use-case.ts · L9–28](../../../frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts#L9-L28)

```typescript
export class SendTransferUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: {
    recipient: RecipientInput;
    amount: number;
    note: string | null;
    idempotencyKey: string;
    otp?: string;
    otpChallengeId?: string | null;
  }): Observable<Either<FailureEntity, TransferResultEntity>> {
    return this.repository.transfer(
      request.recipient,
      request.amount,
      request.note,
      request.idempotencyKey,
      request.otp,
      request.otpChallengeId,
    );
  }
```

เริ่มอ่านจาก constructor ก่อน ตัว use case รับ repository มาแล้วส่งรายละเอียดการโอนต่อให้ ผลที่ได้คือ Observable ที่ส่งต่อข้อผิดพลาดหรือผลการโอน ชั้นนี้ช่วยตั้งชื่อให้การทำงานโดยไม่ผูกกับ Angular

[transfer.repository.impl.ts · L42–48](../../../frontend/src/app/data/repositories/transfer.repository.impl.ts#L42-L48)

```typescript
  // Without a code the call is sent with four arguments, exactly as before the code step.
  return this.api
    .transfer(
      ...withoutTrailingUndefined(recipient, amount, note, idempotencyKey, otp, otpChallengeId),
    )
    .pipe(toEither(toTransferResultEntity));
}
```

ก่อนเรียก HTTP service ตัว implementation จะตัดอาร์กิวเมนต์ท้ายรายการที่ไม่ได้ใช้ออก จากนั้น mapper แปลงผลจาก API เป็น entity ใน domain ส่วน facade ใช้ `foldOrThrow()` เพื่อให้หน้าจอรับทั้งผลสำเร็จและข้อผิดพลาดผ่าน subscription

## วิธีตรวจสอบ

ลองตามค่า idempotency key ในโค้ดทั้งสองช่วง หาก adapter ทำค่านี้หล่นหาย การลองส่งซ้ำจะให้ผลต่างออกไปได้แม้ฟอร์มยืนยันยังเหมือนเดิมทุกอย่าง

---

[เริ่มจากตัวอย่างการโอนเงิน](../concepts.md) · ถัดไป · [Dependency Injection ใน Angular](dependency-injection.md)
