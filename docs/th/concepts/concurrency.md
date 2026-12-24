# คำขอพร้อมกันและ Race Condition

[English](../../en/concepts/concurrency.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## สองแท็บใช้เงิน 100 บาทก้อนเดียวกันพร้อมกันได้ไหม?

แท็บหนึ่งขอ 70 บาทและอีกแท็บขอ 50 บาท การนำไปใช้ที่ไม่ปลอดภัยอาจอ่าน 100 สองครั้งอนุมัติทั้งคู่ และคำนวณยอดคงเหลือแต่ละรายการจากข้อมูลเก่า กระเป๋าเงินตรวจสอบยอดคงเหลือขณะถือล็อคบนแถวที่ได้รับผลกระทบ

```mermaid
flowchart TD
    N0["เริ่มต้นด้วย 100"] --> N1["คำขอแรกล็อกกระเป๋าเงิน"] --> N2["Pay 70"] --> N3["Commit 30"]
    N4["คำขอที่สองสำหรับ 50"] --> N5["รอให้คำแรก commit"] --> N6["Read 30"] --> N7["Reject 50"]
    N3 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferUseCase.java · L188–197](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L188-L197)

```java
if (!"ACTIVE".equals(senderWallet.status()) || !"ACTIVE".equals(recipientWallet.status())) {
    throw new WalletFrozenException();
}

if (senderWallet.balance().compareTo(amount) < 0) {
    throw new InsufficientBalanceException();
}

// Sender wallet is locked above, so concurrent transfers see each other's amounts in the daily sum.
dailyTransferLimitPolicy.check(senderWallet.id(), amount);
```

การตรวจสอบเหล่านี้เกิดขึ้นหลังจากได้รับกระเป๋าเงินทั้งสองแล้ว ไม่ว่าคำขอใดจะชนะล็อคจะมาก่อน ล็อคผู้ส่งยังปกป้องการตรวจสอบรายวันรวมต่อการชำระเงินครั้งที่สองโดยใช้ยอดรวมเก่า

[TransferIntegrationTest.java · L224–227](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L224-L227)

```java
assertThat(succeeded).isEqualTo(5);
assertThat(insufficientCount).isEqualTo(5);
assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("0.00");
assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("500.00");
```

การทดสอบการผสานรวมใช้ตัวอย่างที่แตกต่างกัน การพยายามแข่งขัน 10 ครั้งผลิตความสำเร็จ 5 ครั้งและคำตอบยอดคงเหลือไม่เพียงพอ 5 ครั้ง ตรวจสอบกระเป๋าเงินทั้งสองและจำนวนการตอบรับด้วย

## วิธีตรวจสอบ

กลับลำดับในตัวอย่าง 100 บาท การจ่าย 50 ก่อนเหลือ 50 ดังนั้นคำขอ 70 จึงล้มเหลว ผลลัพธ์ใดก็ถูกต้อง การรับประกันเกี่ยวข้องกับยอดคงเหลือ ไม่ใช่แท็บเบราว์เซอร์ใดชนะ

---

ก่อนหน้า · [การบันทึกบัญชีเดบิตและเครดิตคู่กัน](double-entry.md) · ถัดไป · [การล็อกแถวก่อนแก้ไขข้อมูล](row-locks.md)
