# Concurrency and race conditions

**English** · [ภาษาไทย](../../th/concepts/concurrency.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## Can two browser tabs spend the same 100 THB?

One tab requests 70 THB and the other 50 THB. An unsafe implementation might read 100 twice, approve both, and calculate each balance from stale data. The wallet checks the balance while holding locks on the affected rows.

```mermaid
flowchart TD
    N0["Start with 100"] --> N1["First request locks wallet"] --> N2["Pay 70"] --> N3["Commit 30"]
    N4["Second request for 50"] --> N5["Wait for first commit"] --> N6["Read 30"] --> N7["Reject 50"]
    N3 --> N6
```

## How the wallet implements it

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

These checks happen after acquiring both wallets. Whichever request wins the lock goes first. The sender lock also protects the daily total check against a second payment using the old total.

[TransferIntegrationTest.java · L224–227](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L224-L227)

```java
assertThat(succeeded).isEqualTo(5);
assertThat(insufficientCount).isEqualTo(5);
assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("0.00");
assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("500.00");
```

The integration test uses a different example. Ten competing attempts produce five successes and five insufficient-balance responses. It checks both wallets as well as the response counts.

## What to check

Reverse the order in the 100 THB example. Paying 50 first leaves 50, so the 70 request fails. Either outcome is valid. The guarantee concerns the balance, not which browser tab wins.

---

Previous · [Paired ledger entries](double-entry.md) · Next · [Pessimistic row locking](row-locks.md)
