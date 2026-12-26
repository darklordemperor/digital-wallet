# การฉีด Dependency ผ่าน Constructor ใน Spring

[English](../../en/concepts/spring-dependency-injection.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## ใครจัดเตรียม Service ที่ Controller ต้องใช้?

การโอนต้องการผู้ร่วมทำงานหลายราย Spring แก้ไขพารามิเตอร์คอนสตรัคเตอร์เมื่อสร้างคอนโทรลเลอร์ สิ่งนี้ทำให้วัตถุที่จำเป็นปรากฏในที่เดียวและทำให้การทดสอบสามารถส่งการนำไปใช้ของตัวเองได้

```mermaid
flowchart TD
    N0["Spring context"] --> N1["Transfer use case"] --> N2["ตัวสร้าง constructor ของ Controller"]
    N0 --> N3["โฟลเดอร์ผู้รับ"] --> N2
    N0 --> N4["บริการ OTP และใบเสร็จ"] --> N2 --> N5["Controller พร้อมใช้งาน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferController.java · L51–60](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L51-L60)

```java
public TransferController(
        TransferUseCase transferUseCase,
        RecipientDirectory recipientDirectory,
        TransferOtpService transferOtpService,
        GetTransferReceiptUseCase getTransferReceiptUseCase) {
    this.getTransferReceiptUseCase = getTransferReceiptUseCase;
    this.transferOtpService = transferOtpService;
    this.transferUseCase = transferUseCase;
    this.recipientDirectory = recipientDirectory;
}
```

คอนโทรลเลอร์มีคอนสตรัคเตอร์เดียว Spring สามารถใช้มันได้โดยไม่ต้อง `@Autowired` คอนโทรลเลอร์เก็บการอ้างอิงสำหรับการร้องขอในภายหลัง มันไม่สร้างอะแดปเตอร์ฐานข้อมูลทุกครั้งที่มีคนกดส่ง

[LedgerPostingService.java · L25–31](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L25-L31)

```java
private final WalletRepository walletRepository;
private final LedgerEntryRepository ledgerEntryRepository;

public LedgerPostingService(WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
    this.walletRepository = walletRepository;
    this.ledgerEntryRepository = ledgerEntryRepository;
}
```

บริการบัญชีแยกประเภทใช้รูปแบบเดียวกันกับอินเทอร์เฟซรีโพสิทอรีสองอินเทอร์เฟซ Spring จัดหา beans ที่ตรงกัน บริการสามารถมุ่งเน้นไปที่การอัปเดตยอดเงินและการบันทึกรายการในขณะที่ยอด SQL เป็นเจ้าของโดยอะแดปเตอร์

## วิธีตรวจสอบ

เปรียบเทียบคอนสตรัคเตอร์กับการตั้งค่าใน [`LedgerPostingServiceTest`](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java) การทดสอบหน่วย Java โดยตรงฝึกฝนร่างกายของเมธอด การเรียกใช้ Spring-managed service ก็ยังใช้ [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](transaction-propagation.md) ด้วย

---

ก่อนหน้า · [การเริ่ม Spring Boot และค้นหา Component](spring-boot.md) · ถัดไป · [การสร้างและกำหนดค่า Spring Bean](spring-beans.md)
