# Pessimistic row locking

**English** · [ภาษาไทย](../../th/concepts/row-locks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## Why can a payment wait even when the server is healthy?

A row lock reserves the right to change a particular wallet during a transaction. A competing update waits until the holder commits or rolls back. Unrelated wallets can still be processed concurrently.

```mermaid
sequenceDiagram
    participant A as Payment A
    participant DB as PostgreSQL
    participant B as Payment B
    participant C as Payment C
    A->>DB: Lock wallets 1 and 2
    DB-->>A: Return locked rows
    B->>DB: Request wallets 2 and 5
    Note over DB,B: B waits for wallet 2
    C->>DB: Lock wallets 3 and 4
    DB-->>C: Independent rows available
    A->>DB: Commit and release locks
    DB-->>B: Return rows with current balances
```

## How the wallet implements it

[JdbcWalletRepository.java · L79–92](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java#L79-L92)

```java
private List<Wallet> lockWallets(UUID firstWalletId, UUID secondWalletId) {
    return jdbcClient
            .sql("""
                    SELECT id, user_id, balance, currency, status, created_at, updated_at
                    FROM ledger.wallets
                    WHERE id IN (:firstId, :secondId)
                    ORDER BY id ASC
                    FOR NO KEY UPDATE
                    """)
            .param("firstId", firstWalletId)
            .param("secondId", secondWalletId)
            .query(this::mapWallet)
            .list();
}
```

`FOR NO KEY UPDATE` serializes competing balance updates while allowing other transactions to reference the same wallet ID through a foreign key. The database holds them beyond this Java method until the surrounding transaction ends. The WHERE clause limits the rows selected for locking.

[TransferUseCase.java · L155–158](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L155-L158)

```java
// Lock both wallets in ascending UUID order inside PostgreSQL to prevent deadlocks
List<Wallet> lockedWallets = walletAccounts.lockPair(senderWalletRef.id(), resolved.walletId());
Wallet senderWallet = findWalletById(lockedWallets, senderWalletRef.id());
Wallet recipientWallet = findWalletById(lockedWallets, resolved.walletId());
```

The use case finds sender and recipient by ID in the locked result. Position zero could belong to either person because the query sorts by wallet ID. Assuming the first row is the sender would debit the wrong wallet for some pairs.

## What to check

The repository wraps the lock call in the observation `wallet.db.lock`. If a busy wallet is slow, inspect that duration alongside database activity. It measures the whole call, including query execution.

---

Previous · [Concurrency and race conditions](concurrency.md) · Next · [Deadlock prevention](deadlocks.md)
