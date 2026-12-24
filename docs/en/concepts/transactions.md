# Database transactions

**English** · [ภาษาไทย](../../th/concepts/transactions.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## What happens if writing the second balance fails?

A transfer is one business decision spread across several writes. A partial result could leave the sender poorer without paying the recipient. Spring groups the changes into a transaction, and PostgreSQL makes the committed result visible together.

```mermaid
flowchart TD
    N0["Begin"] --> N1["Transfer record"] --> N2["Both balances"] --> N3["Ledger entries"] --> N4["Audit and outbox"] --> N5["Commit"]
    N2 --> N6["Unexpected write failure"] --> N7["Roll back changes"]
```

## How the wallet implements it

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

The transfer use case defines the transaction boundary. An unhandled database failure rolls back the writes. There is an explicit exception for TransferOtpException. The approval check runs before the transfer insert, so a rejected code can preserve verification state without moving funds.

[LedgerPostingService.java · L41–44](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L41-L44)

```java
@Transactional(propagation = Propagation.MANDATORY)
public Posted postTransfer(Wallet from, Wallet to, BigDecimal amount, UUID transferId) {
    return move(from, to, amount, TRANSFER, transferId);
}
```

MANDATORY means the ledger posting requires an open transaction. The ledger joins the caller’s work. It cannot independently commit a debit before the transfer and its audit record are ready.

## What to check

Follow the calls after the approval check in TransferUseCase. The final event write goes to a database outbox. A direct Kafka send here could publish a message even if a later database write failed.

---

Previous · [Decimal money and PostgreSQL constraints](money.md) · Next · [Paired ledger entries](double-entry.md)
