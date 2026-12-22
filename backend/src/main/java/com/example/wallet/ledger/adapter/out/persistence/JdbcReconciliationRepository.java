package com.example.wallet.ledger.adapter.out.persistence;

import com.example.wallet.ledger.application.port.out.ReconciliationRepository;
import com.example.wallet.ledger.domain.model.ReconciliationReport;
import java.math.BigDecimal;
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

    // FULL JOIN catches both sides: a transfer missing ledger rows, and ledger rows pointing at no transfer.
    @Override
    public long countUnbalancedTransfers() {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM transfers t
                        FULL JOIN (
                            SELECT reference_id,
                                   COUNT(*) AS row_count,
                                   COUNT(*) FILTER (WHERE entry_type = 'TRANSFER_OUT') AS outs,
                                   COUNT(*) FILTER (WHERE entry_type = 'TRANSFER_IN') AS ins,
                                   SUM(amount) FILTER (WHERE entry_type = 'TRANSFER_OUT') AS out_amount,
                                   SUM(amount) FILTER (WHERE entry_type = 'TRANSFER_IN') AS in_amount,
                                   (ARRAY_AGG(wallet_id) FILTER (WHERE entry_type = 'TRANSFER_OUT'))[1] AS out_wallet,
                                   (ARRAY_AGG(wallet_id) FILTER (WHERE entry_type = 'TRANSFER_IN'))[1] AS in_wallet
                            FROM ledger_entries
                            WHERE reference_type = 'TRANSFER'
                            GROUP BY reference_id
                        ) l ON l.reference_id = t.id
                        WHERE t.id IS NULL
                           OR l.reference_id IS NULL
                           OR l.row_count <> 2
                           OR l.outs <> 1
                           OR l.ins <> 1
                           OR l.out_amount <> t.amount
                           OR l.in_amount <> t.amount
                           OR l.out_wallet <> t.from_wallet_id
                           OR l.in_wallet <> t.to_wallet_id
                        """).query(Long.class).single();
    }

    // A reversal debits the original recipient (REVERSAL_OUT) and credits the original sender (REVERSAL_IN).
    @Override
    public long countUnbalancedReversals() {
        long unbalanced = jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM (
                            SELECT r.id, r.amount, t.from_wallet_id, t.to_wallet_id
                            FROM transfer_reversals r
                            JOIN transfers t ON t.id = r.transfer_id
                        ) r
                        FULL JOIN (
                            SELECT reference_id,
                                   COUNT(*) AS row_count,
                                   COUNT(*) FILTER (WHERE entry_type = 'REVERSAL_OUT') AS outs,
                                   COUNT(*) FILTER (WHERE entry_type = 'REVERSAL_IN') AS ins,
                                   SUM(amount) FILTER (WHERE entry_type = 'REVERSAL_OUT') AS out_amount,
                                   SUM(amount) FILTER (WHERE entry_type = 'REVERSAL_IN') AS in_amount,
                                   (ARRAY_AGG(wallet_id) FILTER (WHERE entry_type = 'REVERSAL_OUT'))[1] AS out_wallet,
                                   (ARRAY_AGG(wallet_id) FILTER (WHERE entry_type = 'REVERSAL_IN'))[1] AS in_wallet
                            FROM ledger_entries
                            WHERE reference_type = 'REVERSAL'
                            GROUP BY reference_id
                        ) l ON l.reference_id = r.id
                        WHERE r.id IS NULL
                           OR l.reference_id IS NULL
                           OR l.row_count <> 2
                           OR l.outs <> 1
                           OR l.ins <> 1
                           OR l.out_amount <> r.amount
                           OR l.in_amount <> r.amount
                           OR l.out_wallet <> r.to_wallet_id
                           OR l.in_wallet <> r.from_wallet_id
                        """).query(Long.class).single();
        long statusMismatches = jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM transfers t
                        WHERE (t.status = 'REVERSED')
                              <> EXISTS (SELECT 1 FROM transfer_reversals r WHERE r.transfer_id = t.id)
                        """).query(Long.class).single();
        return unbalanced + statusMismatches;
    }

    @Override
    public long countUnmatchedTopups() {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM topups tp
                        FULL JOIN (
                            SELECT reference_id,
                                   COUNT(*) AS row_count,
                                   SUM(amount) AS amount,
                                   (ARRAY_AGG(wallet_id))[1] AS wallet_id
                            FROM ledger_entries
                            WHERE reference_type = 'TOPUP'
                            GROUP BY reference_id
                        ) l ON l.reference_id = tp.id
                        WHERE tp.id IS NULL
                           OR l.reference_id IS NULL
                           OR l.row_count <> 1
                           OR l.amount <> tp.amount
                           OR l.wallet_id <> tp.wallet_id
                        """).query(Long.class).single();
    }

    @Override
    public BigDecimal sumWalletBalances() {
        return jdbcClient
                .sql("SELECT COALESCE(SUM(balance), 0) FROM wallets")
                .query(BigDecimal.class)
                .single();
    }

    @Override
    public BigDecimal sumTopups() {
        return jdbcClient
                .sql("SELECT COALESCE(SUM(amount), 0) FROM topups")
                .query(BigDecimal.class)
                .single();
    }
}
