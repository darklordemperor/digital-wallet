# การเริ่ม Spring Boot และค้นหา Component

[English](../../en/concepts/spring-boot.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## แอป Java ค้นหา Endpoint สำหรับโอนเงินได้อย่างไร?

เมื่อ wallet เริ่ม Spring สร้าง application context ซึ่งเป็น registry ของวัตถุที่จัดการ วัตถุที่จัดการเรียกว่า bean คลาส application อยู่เหนือ feature packages เพื่อให้ Spring ค้นพบ components ของพวกมัน

```mermaid
flowchart TD
    N0["Java main"] --> N1["Spring application context"] --> N2["สแกนแพ็กเกจกระเป๋าเงิน"] --> N3["Transfer controller"] --> N4["ลงทะเบียนเส้นทางโอน"]
    N1 --> N5["กำหนดโครงสร้างพื้นฐานเว็บ"] --> N4
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[DigitalWalletBackendApplication.java · L6–12](../../../backend/src/main/java/com/example/wallet/DigitalWalletBackendApplication.java#L6-L12)

```java
@SpringBootApplication
public class DigitalWalletBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(DigitalWalletBackendApplication.class, args);
    }
}
```

`SpringApplication`.run เริ่ม context `@SpringBootApplication` เปิด configuration component scanning และ auto-configuration ที่นี่ default scan เริ่มที่ com.example.wallet Boot สามารถจัดโครงสร้างพื้นฐานจาก dependencies และ settings ในขณะที่โครงการจ่าย business classes ของตัวเอง

[TransferController.java · L40–47](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L40-L47)

```java
@RestController
@RequestMapping("/api/v1/transfers")
@Validated
@Tag(name = "Transfers", description = "Concurrency-safe peer-to-peer wallet transfers")
public class TransferController {

    private final TransferUseCase transferUseCase;
    private final RecipientDirectory recipientDirectory;
```

Controller อยู่ใต้ package นั้นใน transfer.adapter.in.web `@RestController` ทำให้ค้นพบและบอก MVC ให้เขียนค่า return ลง HTTP responses การ mapping คลาสจ่าย path ร่วมสำหรับ methods ของมัน

## วิธีตรวจสอบ

เปรียบเทียบ package declarations ในทั้งสองไฟล์ ติดตาม [การจับคู่คำขอใน Spring MVC](spring-mvc.md) เพื่อดูว่า class path กลายเป็น operation เฉพาะอย่างไร การแจ้งเตือน service มี context startup แยกต่างหาก

---

ก่อนหน้า · [การค้นหาอัตโนมัติที่รองรับคีย์บอร์ด](combobox.md) · ถัดไป · [การฉีด Dependency ผ่าน Constructor ใน Spring](spring-dependency-injection.md)
