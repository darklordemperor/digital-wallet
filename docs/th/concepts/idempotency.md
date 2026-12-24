# Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย

[English](../../en/concepts/idempotency.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## มะลิกดส่งอีกครั้งแล้วจะถูกหักเงินสองครั้งไหม?

เซิร์ฟเวอร์อาจ commit ทันทีก่อนการเชื่อมต่อหลุด Mali ไม่เห็นใบเสร็จและต้องการวิธีปลอดภัยในการถามอีกครั้ง Payment key ระบุการดำเนินการที่ต้องการแม้ข้าม HTTP requests แยกกัน

```mermaid
flowchart TD
    N0["คำตอบสูญหาย"] --> N1["ลองใหม่ด้วยคีย์เดิม"] --> N2["ค้นหาผู้ส่งและคีย์"]
    N2 --> N3["รายละเอียดที่ตรงกัน"] --> N4["ผลลัพธ์เดิม"]
    N2 --> N5["รายละเอียดที่เปลี่ยนแปลง"] --> N6["HTTP 409"]
    N2 --> N7["คำสั่งใหม่"] --> N8["ยืนยันและชำระเงิน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transfer.component.ts · L441–449](../../../frontend/src/app/features/transfer/transfer.component.ts#L441-L449)

```typescript
error: (err: unknown) => {
  this.submitting.set(false);
  if (isOutcomeUnknown(err)) {
    // Automatic retries already ran. Keep the same Idempotency-Key: pressing the button again either
    // returns the original transfer or performs it once, never twice.
    this.outcomeUnknown.set(true);
    this.errorMessage.set(OUTCOME_UNKNOWN_MESSAGE);
    return;
  }
```

หน้าจอแยกผลลัพธ์ที่ไม่ทราบจากปฏิเสธที่ยืนยันไว้ การเก็บ key ให้เซิร์ฟเวอร์จดจำคำสั่งเดิมได้ Key ใหม่จะแทนการชำระเงินอื่นแม้เป็นจำนวนเดียวกัน

[TransferUseCase.java · L163–173](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L163-L173)

```java
// Check idempotency after acquiring locks
Optional<Transfer> existing =
        transferRepository.findByFromWalletIdAndIdempotencyKey(senderWallet.id(), trimmedKey);
if (existing.isPresent()) {
    Transfer previous = existing.get();
    if (!previous.requestHash().equals(requestHash)) {
        throw new IdempotencyKeyConflictException(trimmedKey);
    }
    BigDecimal balanceAfter = ledgerPosting
            .findBalanceAfterTransfer(previous.id(), senderWallet.id())
            .orElse(senderWallet.balance());
```

หลังล็อกกระเป๋าเงิน เซิร์ฟเวอร์ตรวจสอบผู้ส่งและ key ร่วมกัน เปรียบเทียบ fingerprint ของคำสั่งที่บันทึกไว้ก่อนเล่นผลลัพธ์ใหม่ สามารถอ่านยอดเงินที่บันทึกไว้สำหรับการโอนนั้นได้แม้ยอดเงินปัจจุบันจะเปลี่ยนไปแล้ว

## วิธีตรวจสอบ

ลองใช้เหตุผลผ่านสามกรณีกับการโอน 70 THB การนำ key และรายละเอียดกลับมาใช้จะคืนการชำระเงิน การเปลี่ยนจำนวนเงินด้วย key นั้นขัดแย้ง การเปลี่ยน key เริ่มต้นการตัดสินใจใหม่รวมถึงการตรวจสอบเงินใหม่

---

ก่อนหน้า · [การป้องกัน Deadlock](deadlocks.md) · ถัดไป · [ปัญหา N+1 และการโหลดข้อมูลเป็นชุด](n-plus-one.md)
