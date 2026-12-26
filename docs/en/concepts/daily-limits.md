# Daily transfer limits

**English** · [ภาษาไทย](../../th/concepts/daily-limits.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payment policies and automation

## Why can a customer with enough money still be unable to pay?

Suppose a wallet has 10,000 THB available but only 500 THB left under its daily sending limit. A 600 THB payment fails the daily rule. This limit measures outgoing value during a calendar day, independently of the current balance.

```mermaid
flowchart TD
    N0["Business date"] --> N1["Find start of day"] --> N2["Sum outgoing transfers"]
    N3["Wallet override or default"] --> N4["Calculate remaining"]
    N2 --> N4 --> N5["Compare requested amount"]
```

## How the wallet implements it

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

The policy uses its configured time zone to calculate the day boundary and next reset. It uses the wallet override when present and otherwise uses the default. Transfers to [another bank](saga.md) count as well; returned ones do not. Remaining allowance is clamped at zero if a lower limit is introduced after earlier payments.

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

The check occurs while the sender wallet is locked. Two competing transfers therefore take turns evaluating the outgoing sum. The available-funds check and the limit check can reject different payments.

## What to check

Read [the rejection logic](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L68-L73). Compare two payments of 300 THB against 500 THB remaining. After the first succeeds, only 200 THB remains even when the wallet still holds enough funds.

---

Previous · [Ledger reconciliation and snapshots](reconciliation.md) · Next · [Post-transfer risk alerts](risk-alerts.md)
