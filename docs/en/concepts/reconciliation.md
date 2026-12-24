# Ledger reconciliation and snapshots

**English** · [ภาษาไทย](../../th/concepts/reconciliation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Data protection and integrity

## How can we check a wallet balance after many payments?

A wallet balance answers how much is available now. Its ledger explains how that amount arose. Reconciliation computes the net of recorded entries independently and compares it to the stored balance. For example, 100 THB credited and 70 debited should leave 30 THB.

```mermaid
flowchart TD
    N0["Ledger entries"] --> N1["Credits minus debits"] --> N2["Compare totals"]
    N3["Stored wallet balance"] --> N2
    N2 --> N4["Mismatch"] --> N5["Count and sample"]
    N2 --> N6["Match"] --> N7["Continue checks"]
```

## How the wallet implements it

[JdbcReconciliationRepository.java · L21–30](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcReconciliationRepository.java#L21-L30)

```java
private static final String MISMATCH_FROM = """
         FROM ledger.wallets w
        LEFT JOIN (
            SELECT wallet_id,
                   SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END) AS net
            FROM ledger.ledger_entries
            GROUP BY wallet_id
        ) l ON l.wallet_id = w.id
        WHERE w.balance <> COALESCE(l.net, 0)
        """;
```

The query groups entries by wallet. Credits add to the net and debits subtract. The left join keeps wallets that have no entries, using zero for their net. A wallet with a nonzero balance and no entries is therefore visible to the check.

[ReconcileLedgerUseCase.java · L52–60](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/ReconcileLedgerUseCase.java#L52-L60)

```java
// REPEATABLE READ: every count, page and sample comes from one snapshot, so they agree with each other.
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public ReconciliationReport run() {
    Instant now = Instant.now(clock);
    long wallets = reconciliationRepository.countWallets();
    long mismatchCount = reconciliationRepository.countMismatches();
    List<ReconciliationReport.Mismatch> sample =
            mismatchCount == 0 ? List.of() : reconciliationRepository.findMismatches(SAMPLE_LIMIT);
    BigDecimal totalBalance = reconciliationRepository.sumWalletBalances();
```

REPEATABLE_READ gives the report one database snapshot. If a payment commits halfway through, the count and sample still describe the same view. The report takes a limited sample when it finds discrepancies.

## What to check

Compare [the reconciliation runbook](../../observability/runbook.md#ledgerreconciliationmismatch) with [paired entries](double-entry.md). A matching net balance alone cannot prove that every transfer has the expected pair of rows.

---

Previous · [Audit trail verification](audit-chain.md) · Next · [Daily transfer limits](daily-limits.md)
