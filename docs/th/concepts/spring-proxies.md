# Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน

[English](../../en/concepts/spring-proxies.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเรียกเมธอดและธุรกรรม

## ทำไมการเรียกเมธอดโอนหลายตัวจึงได้ตัวอย่างเวลาเดียว?

ผู้เรียกภายนอกได้รับตัวแทนรอบบริการที่จัดการ การเรียกจากวิธีการหนึ่งไปยังอีกวิธีการหนึ่งบนวัตถุเดียวกันยังคงอยู่ภายในขอบเขตนั้น สิ่งนี้สำคัญเมื่อมีโอเวอร์โหลดหลายตัวที่มีคำอธิบายความหมายเดียวกัน

```mermaid
flowchart TD
    N0["Caller"] --> N1["Proxy เริ่มจับเวลา"] --> N2["อีเมลล้น"] --> N3["การมอบหมายภายใน"] --> N4["ตรรกะการโอน"] --> N5["Proxy บันทึกตัวอย่างหนึ่งรายการ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferUseCase.java · L80–96](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L80-L96)

```java
@Transactional(noRollbackFor = TransferOtpException.class)
@TrackExecutionTime("transfer")
public TransferResult execute(
        UUID senderUserId,
        String idempotencyKey,
        String recipientEmail,
        BigDecimal rawAmount,
        String rawNote,
        String requestId) {
    return execute(
            senderUserId,
            idempotencyKey,
            RecipientRef.email(recipientEmail.trim().toLowerCase(Locale.ROOT)),
            rawAmount,
            rawNote,
            requestId);
}
```

โอเวอร์โหลดอีเมลทำให้อีเมลเป็นมาตรฐาน สร้างการอ้างอิงผู้รับและเรียกวิธีการ execute อีกวิธีโดยตรง การเรียกภายในไม่ผ่านตัวแทนที่สดใหม่ นาฬิกาเดิมยังคงครอบคลุมงาน

[ExecutionTimingIntegrationTest.java · L55–63](../../../backend/src/test/java/com/example/wallet/ExecutionTimingIntegrationTest.java#L55-L63)

```java
long successBefore = count("transfer", "success");
long errorBefore = count("transfer", "error");

// The email overload delegates to another overload of the same class: self-invocation is not
// intercepted again, so this is exactly one sample.
var result = transferUseCase.execute(
        sender.id(), "timing-" + UUID.randomUUID(), recipient.email(), new BigDecimal("20.00"), null, "req");
assertThat(result.amount()).isEqualByComparingTo("20.00");
assertThat(count("transfer", "success")).isEqualTo(successBefore + 1);
```

การทดสอบการผสานรวมจับค่าตัวนับก่อนการเรียกและตรวจสอบการเปลี่ยนแปลงหลังจากนั้น การโอนครั้งเดียวเพิ่มจำนวนความสำเร็จขึ้นหนึ่งแม้ว่าจะมีการรันวิธีการที่อธิบายความหมายมากกว่าหนึ่งวิธี

## วิธีตรวจสอบ

เปรียบเทียบ [overload](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L98-L110) อื่นๆ กับคำเรียก [bean ledgers แยกต่างหาก](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L212-L214) ตัวหลังสามารถประยุกต์คำแนะนำธุรกรรมของตัวเองได้ การเรียกโดยตรงภายในวัตถุเดียวกันไม่สามารถพึ่งพาการจับตัวแทนที่สดใหม่ได้

---

ก่อนหน้า · [การแยกงานส่วนกลางด้วย Spring AOP](spring-aop.md) · ถัดไป · [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](transaction-propagation.md)
