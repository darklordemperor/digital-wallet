# Spring proxies and self-invocation

**English** · [ภาษาไทย](../../th/concepts/spring-proxies.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Method calls and transactions

## Why does calling several transfer methods produce one timing sample?

An external caller receives a proxy around the managed service. A call from one method to another on the same object stays inside that boundary. This matters when several overloads carry the same annotation.

```mermaid
flowchart TD
    N0["Caller"] --> N1["Proxy starts timing"] --> N2["Email overload"] --> N3["Internal delegation"] --> N4["Transfer logic"] --> N5["Proxy records one sample"]
```

## How the wallet implements it

[TransferUseCase.java · L80–96](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L80-L96)

```java
@Transactional(noRollbackFor = TransferOtpException.class)
@TrackExecutionTime("transfer")
public TransferResult execute(
        UUID senderUserId,
        String idempotencyKey,
        String recipientEmail,
        BigDecimal rawAmount,
        String rawNote,
        String requestId) {
    return execute(
            senderUserId,
            idempotencyKey,
            RecipientRef.email(recipientEmail.trim().toLowerCase(Locale.ROOT)),
            rawAmount,
            rawNote,
            requestId);
}
```

The email overload normalizes the email, creates a recipient reference and calls another execute method directly. The inner call does not go through a fresh proxy. The original timer continues to cover the work.

[ExecutionTimingIntegrationTest.java · L55–63](../../../backend/src/test/java/com/example/wallet/ExecutionTimingIntegrationTest.java#L55-L63)

```java
long successBefore = count("transfer", "success");
long errorBefore = count("transfer", "error");

// The email overload delegates to another overload of the same class: self-invocation is not
// intercepted again, so this is exactly one sample.
var result = transferUseCase.execute(
        sender.id(), "timing-" + UUID.randomUUID(), recipient.email(), new BigDecimal("20.00"), null, "req");
assertThat(result.amount()).isEqualByComparingTo("20.00");
assertThat(count("transfer", "success")).isEqualTo(successBefore + 1);
```

The integration test captures a counter before the call and checks the change afterward. A single transfer increases the success count by one even though more than one annotated method runs.

## What to check

Compare the other [overload](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L98-L110) with the call to [a separate ledger bean](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L212-L214). The latter can apply its own transaction advice. A direct call within the same object cannot rely on fresh proxy interception.

---

Previous · [Aspect-oriented programming with Spring AOP](spring-aop.md) · Next · [Transaction propagation](transaction-propagation.md)
