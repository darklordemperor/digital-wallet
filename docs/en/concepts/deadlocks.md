# Deadlock prevention

**English** · [ภาษาไทย](../../th/concepts/deadlocks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## What if Mali pays Arun while Arun pays Mali?

A deadlock is a circular wait. If each request locks its own sender first, each can hold exactly the row the other needs. A shared ordering rule removes that cycle for this pair.

```mermaid
flowchart TD
    subgraph unsafe["Sender first can lead to a cycle"]
        A["A locks Mali's wallet"] -->|waits for Arun's wallet| B["B locks Arun's wallet"]
        B -->|waits for Mali's wallet| A
    end
    subgraph ordered["Both directions lock the lower ID first"]
        C["A acquires lower ID"] --> D["A acquires higher ID"] --> E["A commits"]
        F["B waits for lower ID"] --> G["B acquires both in order"]
        E -->|releases locks| G
    end
```

## How the wallet implements it

[JdbcWalletRepository.java · L82–86](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java#L82-L86)

```java
SELECT id, user_id, balance, currency, status, created_at, updated_at
FROM ledger.wallets
WHERE id IN (:firstId, :secondId)
ORDER BY id ASC
FOR NO KEY UPDATE
```

PostgreSQL orders the two UUIDs before acquiring the row locks. Both directions use the same query. With the lower ID already locked, the other transaction waits before it can hold the higher ID in this pair.

[TransferIntegrationTest.java · L271–276](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L271-L276)

```java
// Alice: 1000 - (5 * 50) + (5 * 30) = 900.00; Bob: 1000 + 250 - 150 = 1100.00
BigDecimal aliceFinal = walletBalance(alice.walletId());
BigDecimal bobFinal = walletBalance(bob.walletId());
assertThat(aliceFinal).isEqualByComparingTo("900.00");
assertThat(bobFinal).isEqualByComparingTo("1100.00");
assertThat(aliceFinal.add(bobFinal)).isEqualByComparingTo("2000.00");
```

The opposite-direction integration test starts both wallets at 1,000 THB. Five payments of 50 go one way and five of 30 go back. The assertions check individual outcomes as well as the 2,000 THB total.

## What to check

Distinguish waiting from a cycle. A slow first transaction can still cause a timeout. This ordering only addresses callers that acquire these rows consistently. Other resources can introduce different cycles.

---

Previous · [Pessimistic row locking](row-locks.md) · Next · [Idempotency and safe retries](idempotency.md)
