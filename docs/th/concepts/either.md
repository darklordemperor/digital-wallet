# การแปลงข้อผิดพลาด HTTP ด้วย Either

[English](../../en/concepts/either.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · HTTP และการจัดการข้อผิดพลาด

## หน้าจอจัดการการค้นหาที่ล้มเหลวโดยไม่ผูกกับชนิดข้อมูลของ Angular HTTP ได้อย่างไร?

ตัวปรับข้อมูลแปลงผลลัพธ์ HTTP เป็นค่าที่มีความเป็นไปได้สองด้าน ด้านขวาพาตัวประยุกต์ใช้ ด้านซ้ายพาความล้มเหลวที่โดเมนสามารถอธิบายได้ หน้าที่ (facade) ตัดสินใจว่าจะเปิดเผยผลลัพธ์นั้นไปยังผู้เรียกอย่างไร

```mermaid
flowchart TD
    N0["การตอบกลับ HTTP"] --> N1["ตัวปรับข้อมูล"]
    N1 --> N2["DTO ที่สำเร็จ"] --> N3["เอนทิตีด้านขวา"]
    N1 --> N4["ข้อผิดพลาด HTTP"] --> N5["ความล้มเหลวด้านซ้าย"]
    N3 --> N6["Facade"]
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[to-either.ts · L13–25](../../../frontend/src/app/data/repositories/to-either.ts#L13-L25)

```typescript
export function toEither<TDto, TEntity>(
  mapper: (dto: TDto) => TEntity,
): OperatorFunction<TDto, Either<FailureEntity, TEntity>> {
  return (source) =>
    source.pipe(
      map((dto) => right<TEntity, FailureEntity>(mapper(dto))),
      catchError((err: unknown) =>
        err instanceof HttpErrorResponse
          ? of(left<FailureEntity, TEntity>(toFailureEntity(err)))
          : throwError(() => err),
      ),
    );
}
```

ตัวแมปแปลงวัตถุการโอนข้อมูลสำเร็จก่อนห่อหุ้มมัน HttpErrorResponse กลายเป็นค่าความล้มเหลว ข้อยกเว้นที่ไม่คาดคิดจะถูกโยนใหม่ ดังนั้นความผิดพลาดในการเขียนโปรแกรมในตัวแมปจึงไม่ถูกแปลงเป็นคำปฏิเสธเซิร์ฟเวอร์ทั่วไปอย่างเงียบๆ

[either.ts · L41–50](../../../frontend/src/app/domain/shared/either.ts#L41-L50)

```typescript
export function foldOrThrow<L, R>(): OperatorFunction<Either<L, R>, R> {
  return map((result) =>
    result.fold(
      (failure) => {
        throw failure;
      },
      (success) => success,
    ),
  );
}
```

ตัวดำเนินการ foldOrThrow แปลงค่าด้านซ้ายเป็นข้อผิดพลาดที่สังเกตได้ที่ขอบเขตของ facade และคืนค่าด้านขวาเมื่อสำเร็จ นี่คือเหตุผลที่หน้าจอสามารถใช้การสมัครสมาชิกปกติพร้อม callback next และ error ได้

## วิธีตรวจสอบ

เปรียบเทียบ [ที่เก็บการโอนย้าย](../../../frontend/src/app/data/repositories/transfer.repository.impl.ts#L42-L48) กับ [หน้าต่างของมัน](../../../frontend/src/app/features/transfer/data-access/transfer.facade.ts#L77-L79) เมื่อแก้ไขข้อผิดพลาด ให้ระบุว่าคุณทดสอบด้านใดของการแปลงนี้ก่อนจะตัดสินใจว่า mock ควรปล่อยค่าหรือโยน

---

ก่อนหน้า · [การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย](http-errors.md) · ถัดไป · [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](angular-stream-client.md)
