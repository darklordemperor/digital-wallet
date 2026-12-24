# การตรวจข้อมูลด้วย Jakarta Bean Validation

[English](../../en/concepts/bean-validation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · คำขอและข้อผิดพลาด

## รายการโอนเดียวระบุผู้รับสองแบบพร้อมกันได้ไหม?

ผู้ส่งสามารถระบุผู้รับโดยใช้การอ้างอิงแบบมีโครงสร้างหรืออีเมลได้ ก่อนเริ่มการโอน กระเป๋าเงินตรวจสอบรูปแบบฟิลด์และกฎที่ขึ้นอยู่กับทั้งสองฟิลด์ร่วมกัน

```mermaid
flowchart TD
    N0["อ่านเนื้อหาคำขอ"] --> N1["ตรวจสอบจำนวนและฟิลด์ที่ซ้อนกัน"] --> N2["ผู้รับเพียงคนเดียว"]
    N2 --> N3["ใช่และฟิลด์ถูกต้อง"] --> N4["ปรับมาตรฐานผู้รับ"]
    N2 --> N5["ไม่ใช่"] --> N6["ข้อผิดพลาดในการตรวจสอบ"]
    N1 --> N7["ฟิลด์ไม่ถูกต้อง"] --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferController.java · L129–137](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L129-L137)

```java
public record TransferRequest(
        @Valid RecipientInput recipient,

        @Email @Size(max = 255) String recipientEmail,

        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
        BigDecimal amount,

        @Size(max = 255) String note,
```

ตัวควบคุมใช้ `@Valid` กับเนื้อหา `@Valid` ภายในจะไหลไปยังผู้รับที่จัดหาให้ จำนวนเงินเป็นสิ่งที่จำเป็น มีขั้นต่ำ 0.01 และอนุญาตให้มีจำนวนเต็มสูงสุด 17 และทศนิยมสองหลัก หมายเหตุที่เป็นตัวเลือกมีขีดจำกัดความยาวแยกต่างหาก

[TransferController.java · L145–149](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L145-L149)

```java
@AssertTrue(message = "give either recipient or recipientEmail")
public boolean isExactlyOneRecipient() {
    boolean hasEmail = recipientEmail != null && !recipientEmail.isBlank();
    return (recipient != null) != hasEmail;
}
```

คุณสมบัติ boolean เปรียบเทียบการตรวจสอบการปรากฏสองครั้ง เมื่อมีทั้งสองอย่างหรือไม่มีทั้งสองอย่าง ค่าทั้งสองจะเท่ากันและกฎล้มเหลว อีเมลที่ไม่ใช่ค่าว่างยังคงต้องปฏิบัติตามข้อจำกัดอีเมลแยกต่างหาก

## วิธีตรวจสอบ

ลองสี่กรณีบนกระดาษโดยใช้อีเมลที่ถูกต้องและการอ้างอิงที่ถูกต้อง กรณีผู้รับเดียวสองกรณีผ่านกฎนี้เท่านั้น คำขอที่ถูกต้องตามไวยากรณ์ยังสามารถล้มเหลวการตรวจสอบยอดเงินภายใน [ธุรกรรมในฐานข้อมูล](transactions.md)

---

ก่อนหน้า · [การจับคู่คำขอใน Spring MVC](spring-mvc.md) · ถัดไป · [Controller Advice และการจัดการข้อยกเว้น](exception-handling.md)
