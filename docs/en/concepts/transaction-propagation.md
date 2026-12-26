# Transaction propagation

**English** · [ภาษาไทย](../../th/concepts/transaction-propagation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Method calls and transactions

## Can a ledger entry commit independently of the transfer?

The transfer and its ledger posting must agree. Propagation describes what a Spring-managed method should do when its caller already has a database transaction, or when no transaction exists.

```mermaid
flowchart TD
    N0["Transfer entry with REQUIRED"] --> N1["Start or join transaction"] --> N2["Ledger call with MANDATORY"] --> N3["Use same transaction"] --> N4["One completion decision"]
    N5["Caller without transaction"] --> N6["MANDATORY rejects call"]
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

The annotation leaves propagation at `REQUIRED`. An intercepted call starts a transaction if needed or joins the caller’s transaction. The named `noRollbackFor` exception changes a rollback rule, a separate decision from propagation.

[LedgerPostingService.java · L55–59](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L55-L59)

```java
@Override
@Transactional(propagation = Propagation.MANDATORY)
public Posted postTransfer(Wallet from, Wallet to, BigDecimal amount, UUID transferId) {
    return move(from, to, amount, TRANSFER, transferId);
}
```

The [transfer calls the ledger](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L212-L214) through a different bean. `MANDATORY` requires an existing transaction and participates in it. A call through this proxy without a transaction fails before move runs. The ledger method cannot commit just its half of this payment.

## What to check

Compare [the direct service test](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java) with [the transfer integration test](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java). The former exercises the arithmetic and repository calls. A direct instance bypasses the proxy, so that test alone cannot prove propagation is enforced.

---

Previous · [Spring proxies and self-invocation](spring-proxies.md) · Next · [Rollback rules and failed logins](transaction-rollback.md)
