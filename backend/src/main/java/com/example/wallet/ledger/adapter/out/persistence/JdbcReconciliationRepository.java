package com.example.wallet.ledger.adapter.out.persistence;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.ReconciliationReport;
import com.example.wallet.ledger.application.port.out.ReconciliationRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

/**
 * Each wallet's balance must equal the net of its ledger entries. Money moves update the wallet row and insert the
 * ledger rows in one transaction, so a single statement (one snapshot) never sees a half-applied move.
 */
@Repository
public class JdbcReconciliationRepository implements ReconciliationRepository {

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

    private final JdbcClient jdbcClient;

    public JdbcReconciliationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public long countWallets() {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM ledger.wallets")
                .query(Long.class)
                .single();
    }

    @Override
    public long countMismatches() {
        return jdbcClient
                .sql("SELECT COUNT(*)" + MISMATCH_FROM)
                .query(Long.class)
                .single();
    }

    @Override
    public List<ReconciliationReport.Mismatch> findMismatches(int limit) {
        return jdbcClient
                .sql("SELECT w.id, w.balance, COALESCE(l.net, 0) AS ledger_balance" + MISMATCH_FROM
                        + " ORDER BY w.id LIMIT :limit")
                .param("limit", limit)
                .query((rs, rowNum) -> new ReconciliationReport.Mismatch(
                        rs.getObject("id", UUID.class),
                        rs.getBigDecimal("balance"),
                        rs.getBigDecimal("ledger_balance")))
                .list();
    }

    @Override
    public MovementCheck check(String referenceType, List<Movement> movements) {
        // The entry type follows from reference_type and direction (ledger_entries_type_direction_check).
        return jdbcClient
                .sql("""
                        SELECT COUNT(*) FILTER (WHERE l.row_count > 0) AS recorded,
                               COUNT(*) FILTER (
                                   WHERE l.credits <> l.expected_credits
                                      OR l.debits <> l.expected_debits
                                      OR l.row_count <> l.expected_credits + l.expected_debits) AS unbalanced
                        FROM unnest(:ids, :amounts, :debitWallets, :creditWallets)
                                 AS m(id, amount, debit_wallet, credit_wallet)
                        CROSS JOIN LATERAL (
                            SELECT COUNT(*) AS row_count,
                                   COUNT(*) FILTER (WHERE le.direction = 'DEBIT' AND le.wallet_id = m.debit_wallet
                                                      AND le.amount = m.amount) AS debits,
                                   COUNT(*) FILTER (WHERE le.direction = 'CREDIT' AND le.wallet_id = m.credit_wallet
                                                      AND le.amount = m.amount) AS credits,
                                   CASE WHEN m.debit_wallet IS NULL THEN 0 ELSE 1 END AS expected_debits,
                                   CASE WHEN m.credit_wallet IS NULL THEN 0 ELSE 1 END AS expected_credits
                            FROM ledger.ledger_entries le
                            WHERE le.reference_type = :referenceType AND le.reference_id = m.id
                        ) l
                        """)
                .param("ids", uuids(movements, Movement::id))
                .param(
                        "amounts",
                        new SqlArrayValue(
                                "numeric",
                                movements.stream().map(Movement::amount).toArray()))
                .param("debitWallets", uuids(movements, Movement::debitWalletId))
                .param("creditWallets", uuids(movements, Movement::creditWalletId))
                .param("referenceType", referenceType)
                .query((rs, rowNum) -> new MovementCheck(rs.getLong("recorded"), rs.getLong("unbalanced")))
                .single();
    }

    @Override
    public long countReferences(String referenceType) {
        return jdbcClient
                .sql("SELECT COUNT(DISTINCT reference_id) FROM ledger.ledger_entries"
                        + " WHERE reference_type = :referenceType")
                .param("referenceType", referenceType)
                .query(Long.class)
                .single();
    }

    @Override
    public BigDecimal sumWalletBalances() {
        return jdbcClient
                .sql("SELECT COALESCE(SUM(balance), 0) FROM ledger.wallets")
                .query(BigDecimal.class)
                .single();
    }

    private static SqlArrayValue uuids(List<Movement> movements, Function<Movement, UUID> field) {
        return new SqlArrayValue("uuid", movements.stream().map(field).toArray());
    }
}
