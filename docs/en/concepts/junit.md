# JUnit and boundary tests

**English** · [ภาษาไทย](../../th/concepts/junit.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## Is the last satang of the daily allowance still spendable?

A test of a business rule can use a controlled clock and supplied account data. This lets the team check a precise boundary without creating customers, waiting for midnight or starting a server.

```mermaid
flowchart TD
    N0["Fixed date and wallet"] --> N1["Daily limit 5000"] --> N2["Already sent 4000"]
    N2 --> N3["Send 1000"] --> N4["Allowed"]
    N2 --> N5["Send 1000.01"] --> N6["Rejected"]
```

## How the wallet implements it

[DailyTransferLimitPolicyTest.java · L32–34](../../../backend/src/test/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicyTest.java#L32-L34)

```java
private final TransferRepository transferRepository = mock(TransferRepository.class);
private final WalletAccounts walletAccounts = mock(WalletAccounts.class);
private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
```

A fixed clock makes the result independent of the machine’s current date. The policy receives its clock as a dependency. This also lets another test check when the Bangkok business day resets.

[DailyTransferLimitPolicyTest.java · L63–73](../../../backend/src/test/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicyTest.java#L63-L73)

```java
void checkShouldAllowExactlyTheRemainingAmount() {
    given(walletAccounts.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.empty());
    given(transferRepository.sumOutgoingSince(eq(WALLET_ID), any())).willReturn(new BigDecimal("4000.00"));
    DailyTransferLimitPolicy policy = policy("5000.00");

    assertThatCode(() -> policy.check(WALLET_ID, new BigDecimal("1000.00"))).doesNotThrowAnyException();
    assertThatThrownBy(() -> policy.check(WALLET_ID, new BigDecimal("1000.01")))
            .isInstanceOf(DailyTransferLimitExceededException.class)
            .extracting(ex -> ((DomainException) ex).getCode())
            .isEqualTo("DAILY_LIMIT_EXCEEDED");
}
```

The arrange step supplies the amount already used. The two calls exercise values a single satang apart. AssertJ checks both the exception type and the application error code, so an unrelated exception cannot satisfy the test.

## What to check

Read [the policy](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L47-L66) alongside these assertions. If someone accidentally disallows the exact remaining amount, which assertion fails? The concurrency of real database updates is covered separately by [the race test](concurrency-tests.md).

---

Previous · [Scheduled payments and worker coordination](scheduled-transfers.md) · Next · [Mockito and repository doubles](mockito.md)
