# การจับคู่คำขอใน Spring MVC

[English](../../en/concepts/spring-mvc.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · คำขอและข้อผิดพลาด

## คำขอโอนเงินถูกแปลงเป็นการเรียกเมธอด Java ได้อย่างไร?

MVC นำทาง HTTP request ไปยังเมธอดคอนโทรลเลอร์ ส่วนต่าง ๆ ของการโอนมาจากแหล่งต่างกัน ผู้ใช้ที่ลงชื่อเข้าใช้ให้ข้อมูลตัวตนผ่านตัวระบุการยืนยันตัวตน ส่วนหัวระบุการลองใหม่ และเนื้อหาอธิบายการชำระเงิน

```mermaid
flowchart TD
    N0["หลักการผ่านการยืนยันตัวตน"] --> N1["อาร์กิวเมนต์ของ Controller"]
    N2["Header Idempotency"] --> N1
    N3["JSON ที่ผ่านการตรวจสอบแล้ว"] --> N1 --> N4["Transfer use case"] --> N5["คำตอบที่สร้างแล้ว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferController.java · L62–73](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L62-L73)

```java
@PostMapping
@ResponseStatus(HttpStatus.CREATED)
@Operation(summary = "Transfer funds by PromptPay phone, bank account (recipient) or email (recipientEmail)")
public TransferResponse transfer(
        @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
        @Parameter(description = "Unique key to ensure idempotent transfer", required = true)
                @RequestHeader("Idempotency-Key")
                @NotBlank
                @Size(max = 128)
                String idempotencyKey,
        @Valid @RequestBody TransferRequest request) {
    String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
```

การแมปคลาสจัดหา `/api/v1/transfers` `@PostMapping` เลือก POST และ `@ResponseStatus` ประกาศ 201 สำหรับการตอบกลับที่สำเร็จ Spring แก้ไข principal จากตัวระบุการยืนยันตัวตนและอ่านส่วนหัวที่จำเป็นแยกจากเนื้อหาการร้องขอ

[TransferController.java · L80–90](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L80-L90)

```java
TransferResult result = transferUseCase.execute(
        authenticatedUser.userId(),
        idempotencyKey,
        recipient,
        request.amount(),
        request.note(),
        requestId,
        request.otp(),
        request.otpChallengeId(),
        true);
return new TransferResponse(
```

คอนโทรลเลอร์ส่งต่อ ID ผู้ใช้ที่ผ่านการยืนยันตัวตน ผู้รับที่ปรับมาตรฐาน จำนวนเงิน และ ID การร้องขอ มันตั้งค่า userInitiated เป็น true และแมปผลลัพธ์ไปยังบันทึกการตอบกลับ ผู้เรียกไม่สามารถเลือกผู้ส่งที่แตกต่างผ่านฟิลด์ในเนื้อหาได้

## วิธีตรวจสอบ

ติดตาม [`TransferIntegrationTest`](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) จาก POST request ไปยังการยืนยันของบัญชีแยกประเภท เปรียบเทียบ retry key กับ ID การร้องขอ ตัวก่อนระบุการดำเนินการข้ามการพยายามในขณะที่ยอดหลังระบุการร้องขอ

---

ก่อนหน้า · [ลำดับ Filter ใน Spring Security](security-filter-chain.md) · ถัดไป · [การตรวจข้อมูลด้วย Jakarta Bean Validation](bean-validation.md)
