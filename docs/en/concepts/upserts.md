# PostgreSQL upserts for daily summaries

**English** · [ภาษาไทย](../../th/concepts/upserts.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## What if two payments update the same daily report?

A customer can have many transfers but only one summary per day. An upsert lets PostgreSQL create the summary on the first payment and increment the existing row for later payments. The summary is a reporting view of activity and can lag behind the ledger.

```mermaid
flowchart TD
    N0["Payment event"] --> N1["Wallet and date key"]
    N1 --> N2["No row"] --> N3["Insert first total"]
    N1 --> N4["Existing row"] --> N5["Add amount to stored total"]
    N3 --> N6["Daily summary"]
    N5 --> N6
```

## How the wallet implements it

[V2__phase2_kafka.sql · L10–21](../../../backend/src/main/resources/db/migration/V2__phase2_kafka.sql#L10-L21)

```sql
CREATE TABLE daily_wallet_summaries (
    wallet_id      UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    summary_date   DATE           NOT NULL,
    total_in       NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    total_out      NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    transfer_count INTEGER        NOT NULL DEFAULT 0,
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    PRIMARY KEY (wallet_id, summary_date),
    CONSTRAINT daily_wallet_summaries_total_in_non_negative CHECK (total_in >= 0),
    CONSTRAINT daily_wallet_summaries_total_out_non_negative CHECK (total_out >= 0),
    CONSTRAINT daily_wallet_summaries_count_non_negative CHECK (transfer_count >= 0)
);
```

The primary key pairs the wallet with a date. The table keeps incoming and outgoing totals and a transaction count. The original migration shows the table before it moved to the reporting schema.

[JdbcDailySummaryRepository.java · L24–40](../../../backend/src/main/java/com/example/wallet/reporting/adapter/out/persistence/JdbcDailySummaryRepository.java#L24-L40)

```java
public void recordTransferOut(UUID walletId, LocalDate date, BigDecimal amount) {
    jdbcClient
            .sql("""
                    INSERT INTO reporting.daily_wallet_summaries
                        (wallet_id, summary_date, total_out, transfer_count)
                    VALUES (:walletId, :summaryDate, :amount, 1)
                    ON CONFLICT (wallet_id, summary_date)
                    DO UPDATE SET
                        total_out = daily_wallet_summaries.total_out + EXCLUDED.total_out,
                        transfer_count = daily_wallet_summaries.transfer_count + 1,
                        updated_at = NOW()
                    """)
            .param("walletId", walletId)
            .param("summaryDate", date)
            .param("amount", amount)
            .update();
}
```

On a conflict the statement adds the incoming value from EXCLUDED to the total already stored. Two genuine outgoing payments of 70 and 30 THB can therefore produce a 100 THB total without a separate application read followed by a write.

## What to check

Adding the same event twice would still overstate the total. The [consumer deduplication pattern](deduplication.md) protects a different boundary. Compare the backend [summary integration test](../../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java#L70).

---

Previous · [JSONB and relational event metadata](jsonb.md) · Next · [HikariCP connection pooling](connection-pooling.md)
