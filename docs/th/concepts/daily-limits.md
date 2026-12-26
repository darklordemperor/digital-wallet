# วงเงินโอนรายวัน

[English](../../en/concepts/daily-limits.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เงื่อนไขการโอนและงานอัตโนมัติ

## ทำไมลูกค้ามีเงินพอแต่ยังโอนไม่ได้?

สมมติกระเป๋ามี 10,000 บาทพร้อมแต่เหลือ 500 บาทภายใต้ขีดจำกัดการส่งรายวัน การชำระเงิน 600 บาทล้มเหลวตามกฎรายวัน ขีดจำกัดนี้วัดค่าออกในช่วงวันปฏิทินโดยอิสระจากยอดเงินปัจจุบัน

```mermaid
flowchart TD
    N0["วันที่ธุรกิจ"] --> N1["ค้นหาจุดเริ่มต้นของวัน"] --> N2["รวมการโอนเงินขาออก"]
    N3["ครอบงำของกระเป๋าเงินหรือค่าเริ่มต้น"] --> N4["คำนวณส่วนที่เหลือ"]
    N2 --> N4 --> N5["เปรียบเทียบจำนวนที่ขอ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[DailyTransferLimitPolicy.java · L52–65](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L52-L65)

```java
public DailyLimitStatus status(UUID walletId) {
    LocalDate today = LocalDate.now(clock.withZone(zone));
    Instant dayStart = today.atStartOfDay(zone).toInstant();
    Instant resetsAt = today.plusDays(1).atStartOfDay(zone).toInstant();

    Optional<BigDecimal> custom = walletAccounts.findDailyTransferLimit(walletId);
    BigDecimal limit = custom.orElse(defaultLimit);
    BigDecimal used = otherOutgoing.stream()
            .map(other -> other.sumSince(walletId, dayStart))
            .reduce(transferRepository.sumOutgoingSince(walletId, dayStart), BigDecimal::add);
    BigDecimal remaining = limit.subtract(used).max(BigDecimal.ZERO).setScale(2, RoundingMode.UNNECESSARY);
    return new DailyLimitStatus(
            limit, custom.isPresent(), used.setScale(2, RoundingMode.UNNECESSARY), remaining, resetsAt);
}
```

นโยบายใช้เขตเวลาที่ตั้งค่าไว้เพื่อคำนวณขอบเขตวันและรีเซ็ตถัดไป ใช้การทับซ้อนของกระเป๋าก่อนถ้ามี มิฉะนั้นใช้ค่าเริ่มต้น การโอนไป[ธนาคารอื่น](saga.md)ถูกนับด้วย ยกเว้นรายการที่ได้เงินคืน ส่วนที่เหลือถูก clamp ที่ศูนย์หากมีขีดจำกัดต่ำกว่าหลังจากชำระเงินก่อนหน้า

[TransferUseCase.java · L192–200](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L192-L200)

```java
if (senderWallet.balance().compareTo(amount) < 0) {
    throw new InsufficientBalanceException();
}

// Sender wallet is locked above, so concurrent transfers see each other's amounts in the daily sum.
dailyTransferLimitPolicy.check(senderWallet.id(), amount);
if (userInitiated) {
    transferOtpService.authorize(senderUser.id(), recipient, amount, otpChallengeId, otp);
}
```

การตรวจสอบเกิดขึ้นขณะกระเป๋าส่งถูกล็อก การโอนสองรายการจึงสลับกันประเมินผลรวมที่ออก การตรวจสอบเงินพร้อมใช้และการตรวจสอบขีดจำกัดสามารถปฏิเสธการชำระเงินต่างกัน

## วิธีตรวจสอบ

อ่าน [ตรรกะการปฏิเสธ](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L68-L73) เปรียบเทียบการชำระเงินสองครั้ง 300 บาทกับ 500 บาทที่เหลือ หลังจากครั้งแรกสำเร็จ เหลือ 200 บาทแม้กระเป๋ายังมีเงินพอ

---

ก่อนหน้า · [การกระทบยอดบัญชีและ Snapshot](reconciliation.md) · ถัดไป · [การแจ้งเตือนความเสี่ยงหลังโอนเงิน](risk-alerts.md)
