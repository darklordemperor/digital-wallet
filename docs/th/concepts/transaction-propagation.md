# การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation

[English](../../en/concepts/transaction-propagation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเรียกเมธอดและธุรกรรม

## รายการบัญชี Commit แยกจากธุรกรรมการโอนได้ไหม?

Transfer และ ledger posting ต้องสอดคล้องกัน การแพร่กระจายอธิบายว่า Spring-managed method ควรทำเมื่อ caller มีฐานข้อมูลธุรกรรมอยู่แล้ว หรือเมื่อไม่มีธุรกรรมเลย

```mermaid
flowchart TD
    N0["รายการโอนด้วย REQUIRED"] --> N1["เริ่มต้นหรือเข้าร่วมธุรกรรม"] --> N2["เรียกใช้บัญชีแยกประเภทด้วย MANDATORY"] --> N3["ใช้ธุรกรรมเดียวกัน"] --> N4["การตัดสินใจเสร็จสิ้นหนึ่งครั้ง"]
    N5["ผู้เรียกโดยไม่มีธุรกรรม"] --> N6["MANDATORY ปฏิเสธการเรียก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferUseCase.java · L118–129](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L118-L129)

```java
@Transactional(noRollbackFor = TransferOtpException.class)
@TrackExecutionTime("transfer")
public TransferResult execute(
        UUID senderUserId,
        String idempotencyKey,
        RecipientRef recipient,
        BigDecimal rawAmount,
        String rawNote,
        String requestId,
        String otp,
        UUID otpChallengeId,
        boolean userInitiated) {
```

Annotation ทิ้งการแพร่กระจายไว้ที่ `REQUIRED` การเรียกที่ถูกจับจะเริ่มต้นธุรกรรมหากจำเป็นหรือเข้าร่วมธุรกรรมของ caller ส่วนข้อยกเว้น `noRollbackFor` ที่ระบุจะเปลี่ยนกฎ rollback ซึ่งเป็นการตัดสินใจแยกต่างหากจากการแพร่กระจาย

[LedgerPostingService.java · L40–44](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L40-L44)

```java
@Override
@Transactional(propagation = Propagation.MANDATORY)
public Posted postTransfer(Wallet from, Wallet to, BigDecimal amount, UUID transferId) {
    return move(from, to, amount, TRANSFER, transferId);
}
```

ผ่าน [transfer เรียก ledger](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L212-L214) ผ่าน bean ที่ต่างกัน `MANDATORY` ต้องการธุรกรรมที่มีอยู่และเข้าร่วมในธุรกรรมนั้น การเรียกผ่าน proxy นี้โดยไม่มีธุรกรรมจะล้มเหลวก่อน move ทำงาน Ledger method ไม่สามารถ commit ครึ่งส่วนของการชำระเงินนี้เพียงอย่างเดียว

## วิธีตรวจสอบ

เปรียบเทียบ [การทดสอบบริการโดยตรง](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java) กับ [การทดสอบการรวมการโอนเงิน](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) ตัวก่อนทดสอบการคำนวณและการเรียก repository ส่วน instance โดยตรงจะข้าม proxy ทำให้การทดสอบเพียงอย่างเดียวไม่สามารถพิสูจน์ว่าการแพร่กระจายถูกบังคับ

---

ก่อนหน้า · [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](spring-proxies.md) · ถัดไป · [กฎ Rollback เมื่อเข้าสู่ระบบไม่สำเร็จ](transaction-rollback.md)
