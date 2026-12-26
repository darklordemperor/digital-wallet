# Saga: การโอนไปธนาคารอื่น

[English](../../en/concepts/saga.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · กฎการชำระเงินและงานอัตโนมัติ

## ถ้าธนาคารอื่นไม่ตอบ เงินจะเป็นอย่างไร?

ไม่มี transaction ไหนครอบคลุมสองธนาคารได้ ระบบจึงหักเงินใน transaction หนึ่ง แล้วถามธนาคารอื่นทีหลังกี่ครั้งก็ได้ ขั้นหลัง rollback ขั้นก่อนไม่ได้ จึงต้องมีขั้นที่ชดเชยแทน คือการคืนเงิน

```mermaid
flowchart TD
    N0["เงินออกจากกระเป๋า"] --> N1["ถามธนาคารอื่น"]
    N1 --> N2["จ่ายแล้ว"] --> N3["สำเร็จ"]
    N1 --> N4["ปฏิเสธ"] --> N5["คืนเงิน"]
    N1 --> N6["ไม่ตอบ"] --> N7["ถามซ้ำ แล้วจึงขอยกเลิก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[SettleBankTransfersUseCase.java · L121–140](../../../backend/src/main/java/com/example/wallet/interbank/application/usecase/SettleBankTransfersUseCase.java#L121-L140)

```java
private void settle(BankTransfer transfer) {
    try {
        boolean givingUp = Instant.now(clock).isAfter(transfer.createdAt().plus(giveUpAfter));
        Answer answer = givingUp
                ? otherBank.cancel(transfer.id())
                : otherBank.send(
                        new Order(transfer.id(), transfer.accountNumber(), transfer.amount(), transfer.note()));
        switch (answer.state()) {
            case COMPLETED -> complete(transfer);
            case REJECTED -> refund(transfer, answer.reason() == null ? "Refused" : answer.reason());
            case CANCELLED -> refund(transfer, "The other bank did not answer in time");
            default -> askAgainLater(transfer, answer.state().name());
        }
    } catch (NoAnswerException ex) {
        askAgainLater(transfer, ex.getMessage());
    } catch (RuntimeException ex) {
        // The lease runs out, and then somebody tries again.
        log.error("Bank transfer {} could not be worked on", transfer.id(), ex);
    }
}
```

ความเงียบไม่ใช่การปฏิเสธ ธนาคารอาจจ่ายไปแล้วก่อนสายจะหลุด เมื่อเกินเวลา ระบบจึงขอให้ธนาคารยกเลิก และคืนเงินต่อเมื่อธนาคารยืนยันว่าจะไม่จ่าย

[CreateBankTransferUseCase.java · L112–124](../../../backend/src/main/java/com/example/wallet/interbank/application/usecase/CreateBankTransferUseCase.java#L112-L124)

```java
confirmation.authorizeOutgoing(userId, wallet.id(), account, amount, command.otpChallengeId(), command.otp());

BankTransfer transfer = repository.insert(new NewBankTransfer(
        wallet.id(), userId, key, requestHash, account.value(), display(account), amount, note));
ledgerPosting.postBankOut(wallet, amount, transfer.id());
auditTrail.record(new AuditLog(
        userId,
        "BANK_TRANSFER_CREATED",
        "BANK_TRANSFER",
        transfer.id(),
        command.requestId(),
        "{\"amount\":\"" + amount.toPlainString() + "\"}"));
return transfer;
```

การหักเงินและแถวของรายการที่ค้างอยู่ใน transaction เดียวกัน ถ้า backend ดับทันทีหลังจากนั้น อีกตัวจะเจอแถวนี้แล้วทำต่อ

## วิธีตรวจสอบ

เปิด Compose แล้วโอนไปบัญชีที่ลงท้าย 0001 ถึง 0006 [ตารางนี้](../../operations.md#transfers-to-another-bank)บอกว่าธนาคารจำลองทำอะไร ลองหยุด container other-bank กลางทาง รายการจะค้างไว้ และจบเองเมื่อธนาคารกลับมา เทียบกับ [outbox](outbox.md) ซึ่งแก้ปัญหาเดียวกันสำหรับ event

---

ก่อนหน้า · [การออกเวอร์ชันแบบ Canary](canary-release.md) · [กลับไปหน้าเรื่องการชำระเงิน](../concepts.md)
