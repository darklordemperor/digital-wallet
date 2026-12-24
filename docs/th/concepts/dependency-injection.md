# Dependency Injection ใน Angular

[English](../../en/concepts/dependency-injection.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · สถาปัตยกรรม

## Angular รู้ได้อย่างไรว่าต้องใช้ Repository ตัวไหน?

การเปิดหน้าจอการชำระเงินสร้างห่วงโซ่ของการพึ่งพา ไฟล์เดียวคือรากของการประกอบที่ตัดสินใจว่าคลาสที่เป็นรูปธรรมใดจัดหาการพึ่งพาเหล่านั้น สิ่งนี้รักษาการตัดสินใจให้ห่างจากหน้าจอแต่ละหน้าจอ

```mermaid
flowchart TD
    N0["TransferFacade ขอใช้กรณี"] --> N1["โรงงาน Provider"] --> N2["SendTransferUseCase"]
    N3["โทเค็น Repository"] --> N4["TransferRepositoryImpl"] --> N1
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[injection.ts · L81](../../../frontend/src/app/injection.ts#L81)

```typescript
{ provide: TransferRepository, useClass: TransferRepositoryImpl },
```

ประเภท repository เป็น token แบบ runtime เมื่อ Angular แก้ไข token นั้นจะสร้างการนำไปใช้ที่ลงทะเบียนซึ่งสามารถฉีด API client ได้

[injection.ts · L150–155](../../../frontend/src/app/injection.ts#L150-L155)

```typescript
export function useCase<TUseCase, TRepository>(
  type: new (repository: TRepository) => TUseCase,
  repository: abstract new (...args: never[]) => TRepository,
): Provider {
  return { provide: type, useFactory: (repo: TRepository) => new type(repo), deps: [repository] };
}
```

ตัวช่วยขอให้ Angular แก้ไขการพึ่งพาหนึ่งผ่าน `deps` มันส่งผลลัพธ์เข้าสู่ตัวสร้าง TypeScript แบบธรรมดา การลงทะเบียน `useCase(SendTransferUseCase, TransferRepository)` ใช้ตัวช่วยนี้สำหรับโฟลว์การชำระเงิน

## วิธีตรวจสอบ

เปิดไฟล์ provider แล้วค้นหา `SendTransferUseCase` ใน unit test เราสามารถส่ง repository จำลองเข้า constructor เดิมเพื่อทดสอบโดยไม่ต้องเชื่อมต่อเครือข่าย

---

ก่อนหน้า · [Clean Architecture กับการโอนเงิน](clean-architecture.md) · ถัดไป · [การแบ่งโมดูลใน Modular Monolith](modular-monolith.md)
