# Idempotency and safe retries

**English** · [ภาษาไทย](../../th/concepts/idempotency.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## Did Mali pay twice when she pressed Send again?

The server may commit just before a connection drops. Mali sees no receipt and needs a safe way to ask again. A payment key identifies the intended operation even across separate HTTP requests.

```mermaid
flowchart TD
    N0["Reply lost"] --> N1["Retry with original key"] --> N2["Look up sender and key"]
    N2 --> N3["Matching details"] --> N4["Return original result"]
    N2 --> N5["Changed details"] --> N6["HTTP 409"]
    N2 --> N7["New instruction"] --> N8["Validate and pay"]
```

## How the wallet implements it

[transfer.component.ts · L459–467](../../../frontend/src/app/features/transfer/transfer.component.ts#L459-L467)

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

The screen distinguishes an unknown outcome from a confirmed rejection. Keeping the key lets the server recognize the original instruction. A new key would represent another payment, even for the same amount.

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

After locking the wallet, the server checks the sender and key together. It compares the stored request fingerprint before replaying the result. It can read the balance recorded for that transfer even if the current balance has since changed.

## What to check

Try reasoning through three cases with a 70 THB transfer. Reusing the key and details returns the payment. Changing the amount with that key conflicts. Changing the key starts a fresh decision including a new funds check.

---

Previous · [Deadlock prevention](deadlocks.md) · Next · [N+1 queries and batch loading](n-plus-one.md)
