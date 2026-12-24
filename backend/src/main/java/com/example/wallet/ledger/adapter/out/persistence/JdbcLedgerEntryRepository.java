package com.example.wallet.ledger.adapter.out.persistence;

import com.example.wallet.ledger.api.LedgerTotals.Totals;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.domain.model.HistoryEntry;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.shared.domain.model.HistoryCursor;
import com.example.wallet.shared.domain.model.PagedResult;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcLedgerEntryRepository implements LedgerEntryRepository {

    private static final String HISTORY_SELECT = """
            SELECT le.id, le.wallet_id, le.counterparty_wallet_id, le.entry_type, le.direction,
                   le.amount, le.balance_after, le.reference_type, le.reference_id, le.created_at,
                   cw.user_id AS counterparty_user_id
            FROM ledger.ledger_entries le
            LEFT JOIN ledger.wallets cw ON cw.id = le.counterparty_wallet_id
            """;

    private final JdbcClient jdbcClient;

    public JdbcLedgerEntryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public LedgerEntry insert(
            UUID walletId,
            UUID counterpartyWalletId,
            String entryType,
            String direction,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String referenceType,
            UUID referenceId) {
        return jdbcClient
                .sql("""
                        INSERT INTO ledger.ledger_entries (
                            wallet_id,
                            counterparty_wallet_id,
                            entry_type,
                            direction,
                            amount,
                            balance_after,
                            reference_type,
                            reference_id
                        )
                        VALUES (
                            :walletId,
                            :counterpartyWalletId,
                            :entryType,
                            :direction,
                            :amount,
                            :balanceAfter,
                            :referenceType,
                            :referenceId
                        )
                        RETURNING id, wallet_id, counterparty_wallet_id, entry_type, direction,
                                  amount, balance_after, reference_type, reference_id, created_at
                        """)
                .param("walletId", walletId)
                .param("counterpartyWalletId", counterpartyWalletId, Types.OTHER)
                .param("entryType", entryType)
                .param("direction", direction)
                .param("amount", amount)
                .param("balanceAfter", balanceAfter)
                .param("referenceType", referenceType)
                .param("referenceId", referenceId)
                .query(this::mapLedgerEntry)
                .single();
    }

    @Override
    public Optional<LedgerEntry> findByReferenceAndWalletId(String referenceType, UUID referenceId, UUID walletId) {
        return jdbcClient
                .sql("""
                        SELECT id, wallet_id, counterparty_wallet_id, entry_type, direction,
                               amount, balance_after, reference_type, reference_id, created_at
                        FROM ledger.ledger_entries
                        WHERE reference_type = :referenceType
                          AND reference_id = :referenceId
                          AND wallet_id = :walletId
                        """)
                .param("referenceType", referenceType)
                .param("referenceId", referenceId)
                .param("walletId", walletId)
                .query(this::mapLedgerEntry)
                .optional();
    }

    @Override
    public PagedResult<HistoryEntry> findTransactions(
            UUID walletId, Instant from, Instant to, String entryType, int page, int size) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = buildTransactionFilter(walletId, from, to, entryType, params);

        String countSql = "SELECT COUNT(*) FROM ledger.ledger_entries le" + where;
        JdbcClient.StatementSpec countSpec = jdbcClient.sql(countSql);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            countSpec = countSpec.param(entry.getKey(), entry.getValue());
        }
        long totalElements = countSpec.query(Long.class).single();

        String dataSql =
                HISTORY_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit OFFSET :offset";

        JdbcClient.StatementSpec dataSpec = jdbcClient.sql(dataSql);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            dataSpec = dataSpec.param(entry.getKey(), entry.getValue());
        }
        List<HistoryEntry> items = dataSpec.param("limit", size)
                .param("offset", (long) page * size)
                .query(this::mapHistoryEntry)
                .list();

        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PagedResult<>(items, page, size, totalElements, totalPages);
    }

    @Override
    public List<HistoryEntry> findTransactionsBefore(
            UUID walletId, Instant from, Instant to, String entryType, HistoryCursor after, int limit) {
        Map<String, Object> params = new LinkedHashMap<>();
        StringBuilder where = new StringBuilder(buildTransactionFilter(walletId, from, to, entryType, params));
        if (after != null) {
            // Row comparison matches the index order, so Postgres seeks instead of skipping OFFSET rows.
            where.append(" AND (le.created_at, le.id) < (:afterTs, :afterId)");
            params.put("afterTs", OffsetDateTime.ofInstant(after.createdAt(), ZoneOffset.UTC));
            params.put("afterId", after.id());
        }
        JdbcClient.StatementSpec spec =
                jdbcClient.sql(HISTORY_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.param(entry.getKey(), entry.getValue());
        }
        return spec.param("limit", limit).query(this::mapHistoryEntry).list();
    }

    @Override
    public int streamTransactions(
            UUID walletId, Instant from, Instant to, String entryType, int maxRows, Consumer<HistoryEntry> consumer) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = buildTransactionFilter(walletId, from, to, entryType, params);
        String sql = HISTORY_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit";

        JdbcClient.StatementSpec spec = jdbcClient.sql(sql);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.param(entry.getKey(), entry.getValue());
        }
        int[] count = {0};
        // RowCallbackHandler hands rows over one at a time instead of building a List.
        spec.param("limit", maxRows).query((ResultSet rs) -> {
            consumer.accept(mapHistoryEntry(rs, count[0]));
            count[0]++;
        });
        return count[0];
    }

    @Override
    public Totals sumBetween(UUID walletId, Instant start, Instant end) {
        return jdbcClient
                .sql("""
                        SELECT COALESCE(SUM(amount) FILTER (WHERE direction = 'CREDIT'), 0) AS total_in,
                               COALESCE(SUM(amount) FILTER (WHERE direction = 'DEBIT'), 0)  AS total_out,
                               COALESCE(SUM(amount) FILTER (WHERE entry_type = 'TOPUP'), 0) AS topups,
                               COUNT(*) AS entry_count
                        FROM ledger.ledger_entries
                        WHERE wallet_id = :walletId AND created_at >= :start AND created_at < :end
                        """)
                .param("walletId", walletId)
                .param("start", OffsetDateTime.ofInstant(start, ZoneOffset.UTC))
                .param("end", OffsetDateTime.ofInstant(end, ZoneOffset.UTC))
                .query((rs, rowNum) -> new Totals(
                        rs.getBigDecimal("total_in"),
                        rs.getBigDecimal("total_out"),
                        rs.getBigDecimal("topups"),
                        rs.getLong("entry_count")))
                .single();
    }

    private static String buildTransactionFilter(
            UUID walletId, Instant from, Instant to, String entryType, Map<String, Object> params) {
        StringBuilder where = new StringBuilder(" WHERE le.wallet_id = :walletId");
        params.put("walletId", walletId);
        if (from != null) {
            where.append(" AND le.created_at >= :fromTs");
            params.put("fromTs", OffsetDateTime.ofInstant(from, ZoneOffset.UTC));
        }
        if (to != null) {
            where.append(" AND le.created_at <= :toTs");
            params.put("toTs", OffsetDateTime.ofInstant(to, ZoneOffset.UTC));
        }
        if (entryType != null) {
            where.append(" AND le.entry_type = :entryType");
            params.put("entryType", entryType);
        }
        return where.toString();
    }

    private HistoryEntry mapHistoryEntry(ResultSet rs, int rowNum) throws SQLException {
        return new HistoryEntry(mapLedgerEntry(rs, rowNum), rs.getObject("counterparty_user_id", UUID.class));
    }

    private LedgerEntry mapLedgerEntry(ResultSet rs, int rowNum) throws SQLException {
        return new LedgerEntry(
                rs.getObject("id", UUID.class),
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("counterparty_wallet_id", UUID.class),
                rs.getString("entry_type"),
                rs.getString("direction"),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("balance_after"),
                rs.getString("reference_type"),
                rs.getObject("reference_id", UUID.class),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
