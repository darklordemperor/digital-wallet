# Mockito and repository doubles

**English** · [ภาษาไทย](../../th/concepts/mockito.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## How do we test a ledger posting without touching a database?

A mock stands in for a collaborator and records how the service uses it. Here the real ledger posting logic calculates balances. The test controls how the repositories respond and checks which writes were requested.

```mermaid
flowchart TD
    N0["Test inputs"] --> N1["Real LedgerPostingService"]
    N1 --> N2["Mock wallet repository"] --> N3["Return updated wallet"]
    N1 --> N4["Mock entry repository"] --> N5["Record calls"]
    N5 --> N6["Verify order and amounts"]
```

## How the wallet implements it

[LedgerPostingServiceTest.java · L31–40](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java#L31-L40)

```java
private final WalletRepository wallets = mock(WalletRepository.class);
private final LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
private final LedgerPostingService service = new LedgerPostingService(wallets, entries);

@BeforeEach
void setUp() {
    given(wallets.updateBalance(any(), any()))
            .willAnswer(inv -> wallet(
                    inv.getArgument(0), inv.<BigDecimal>getArgument(1).toPlainString()));
}
```

The test constructs the service with two mocks. The wallet stub returns a wallet containing the balance the service asked it to save. The calculation remains in the real service.

[LedgerPostingServiceTest.java · L77–87](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java#L77-L87)

```java
private void assertMoved(Posted posted, String type) {
    BigDecimal fromAfter = new BigDecimal("70.00");
    BigDecimal toAfter = new BigDecimal("35.00");
    assertThat(posted.from().balance()).isEqualByComparingTo(fromAfter);
    assertThat(posted.to().balance()).isEqualByComparingTo(toAfter);
    InOrder order = inOrder(wallets, entries);
    order.verify(wallets).updateBalance(FROM, fromAfter);
    order.verify(wallets).updateBalance(TO, toAfter);
    order.verify(entries).insert(FROM, TO, type + "_OUT", "DEBIT", AMOUNT, fromAfter, type, REFERENCE);
    order.verify(entries).insert(TO, FROM, type + "_IN", "CREDIT", AMOUNT, toAfter, type, REFERENCE);
    verifyNoMoreInteractions(wallets, entries);
```

The test checks the returned balances, then verifies both updates and the debit and credit in order. The final assertion catches extra calls to these mocks. The ordering check also means a deliberate change in write order needs review.

## What to check

A passing mock test cannot tell whether a SQL column exists or a transaction rolls back. Follow [the integration test](mockmvc.md) for checks against stored rows.

---

Previous · [JUnit and boundary tests](junit.md) · Next · [Testcontainers and Spring service connections](testcontainers.md)
