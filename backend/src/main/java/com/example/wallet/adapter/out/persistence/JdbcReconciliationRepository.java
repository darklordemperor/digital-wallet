package com.example.wallet.adapter.out.persistence;

import com.example.wallet.application.port.out.ReconciliationRepository;
import com.example.wallet.domain.model.ReconciliationReport;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Each wallet's balance must equal the net of its ledger entries. Money moves update the wallet row and insert the
 * ledger rows in one transaction, so a single statement (one snapshot) never sees a half-applied move.
 */
@Repository
public class JdbcReconciliationRepository implements ReconciliationRepository {

    private static final String MISMATCH_FROM = """
             FROM wallets w
            LEFT JOIN (
                SELECT wallet_id,
                       SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END) AS net
                FROM ledger_entries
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
        return jdbcClient.sql("SELECT COUNT(*) FROM wallets").query(Long.class).single();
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
}
