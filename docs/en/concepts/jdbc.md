# JdbcClient and bound SQL parameters

**English** · [ภาษาไทย](../../th/concepts/jdbc.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## How does the daily limit check ask PostgreSQL for a total?

A repository translates a business question into SQL. The wallet uses Spring JdbcClient with named parameters. A sender ID and the start of the business day are supplied separately from the SQL text.

```mermaid
flowchart TD
    N0["Daily limit policy"] --> N1["Repository method"] --> N2["Bind wallet ID and timestamp"] --> N3["PostgreSQL sum"] --> N4["BigDecimal result"]
```

## How the wallet implements it

[JdbcTransferRepository.java · L127–139](../../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java#L127-L139)

```java
public BigDecimal sumOutgoingSince(UUID fromWalletId, Instant since) {
    // Reversed transfers gave the money back, so they no longer use up the sender's daily limit.
    return jdbcClient
            .sql("""
                    SELECT COALESCE(SUM(amount), 0)
                    FROM transfer.transfers
                    WHERE from_wallet_id = :fromWalletId AND created_at >= :since AND status = 'COMPLETED'
                    """)
            .param("fromWalletId", fromWalletId)
            .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
            .query(BigDecimal.class)
            .single();
}
```

The statement filters by sender, time and completed status. COALESCE gives the first transfer of the day a starting total of zero. The result is a decimal amount that the policy can compare with the remaining allowance.

[V6__daily_transfer_limit.sql · L4–10](../../../backend/src/main/resources/db/migration/V6__daily_transfer_limit.sql#L4-L10)

```sql
ALTER TABLE wallets
    ADD COLUMN daily_transfer_limit NUMERIC(19, 2) NULL,
    ADD CONSTRAINT wallets_daily_transfer_limit_positive_check
        CHECK (daily_transfer_limit IS NULL OR daily_transfer_limit > 0);

-- Sum of today's outgoing transfers per sender, evaluated on every transfer.
CREATE INDEX idx_transfers_from_wallet_created ON transfers (from_wallet_id, created_at);
```

The migration stores an optional wallet-specific limit and adds a composite index for sender and creation time. The index helps narrow the rows for a wallet and a time range. The sum still needs the matching amounts.

## What to check

Compare [the business day calculation](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L52-L63) with the bound timestamp. Changing the configured day boundary can change the total even when the SQL remains identical.

---

Previous · [Partial indexes and pending work](partial-indexes.md) · Next · [JSONB and relational event metadata](jsonb.md)
