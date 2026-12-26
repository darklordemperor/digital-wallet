# ธุรกรรมในฐานข้อมูล

[English](../../en/concepts/transactions.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## ถ้าอัปเดตยอดเงินของกระเป๋าใบที่สองไม่สำเร็จจะเกิดอะไรขึ้น?

การโอนคือการตัดสินใจทางธุรกิจหนึ่งที่ถูกกระจายไปทั่วหลายการเขียน ผลลัพธ์บางส่วนอาจทำให้ผู้ส่งมีเงินน้อยลงโดยไม่จ่ายให้ผู้รับ Spring จัดกลุ่มการเปลี่ยนแปลงเป็นธุรกรรม และ PostgreSQL ทำให้ผลลัพธ์ที่ Commit แล้วปรากฏพร้อมกัน

```mermaid
flowchart TD
    N0["เริ่ม"] --> N1["บันทึกการโอน"] --> N2["ยอดคงเหลือทั้งสองฝ่าย"] --> N3["รายการใน ledger"] --> N4["ตรวจสอบและกล่องออก"] --> N5["ยืนยันธุรกรรม"]
    N2 --> N6["การเขียนล้มเหลวที่ไม่คาดคิด"] --> N7["เลื่อนกลับการเปลี่ยนแปลง"]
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

กรณีการใช้งานการโอนกำหนดขอบเขตธุรกรรม ความล้มเหลวของฐานข้อมูลที่ไม่ได้รับการจัดการจะ Rollback การเขียน มีข้อยกเว้นชัดเจนสำหรับ TransferOtpException การตรวจสอบการอนุมัติทำงานก่อนการแทรกการโอน ดังนั้นรหัสที่ถูกปฏิเสธจึงสามารถรักษาสถานะการตรวจสอบไว้โดยไม่เคลื่อนย้ายเงินทุน

[LedgerPostingService.java · L56–59](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L56-L59)

```java
@Transactional(propagation = Propagation.MANDATORY)
public Posted postTransfer(Wallet from, Wallet to, BigDecimal amount, UUID transferId) {
    return move(from, to, amount, TRANSFER, transferId);
}
```

MANDATORY หมายความว่า การบันทึกในบัญชีแยกประเภทต้องการธุรกรรมที่เปิดอยู่ บัญชีแยกประเภทเข้าร่วมงานของผู้เรียก มันไม่สามารถ Commit การตัดเงินได้อย่างอิสระก่อนที่การโอนและบันทึกตรวจสอบจะพร้อม

## วิธีตรวจสอบ

ติดตามการเรียกหลังจากการตรวจสอบการอนุมัติใน TransferUseCase การเขียนเหตุการณ์สุดท้ายไปยังฐานข้อมูล outbox การส่ง Kafka โดยตรงที่นี่อาจเผยแพร่ข้อความแม้ว่าการเขียนฐานข้อมูลภายหลังจะล้มเหลว

---

ก่อนหน้า · [จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL](money.md) · ถัดไป · [การบันทึกบัญชีเดบิตและเครดิตคู่กัน](double-entry.md)
