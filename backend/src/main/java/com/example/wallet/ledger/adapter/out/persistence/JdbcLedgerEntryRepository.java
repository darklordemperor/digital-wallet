package com.example.wallet.ledger.adapter.out.persistence;

import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.ledger.domain.model.TransactionItem;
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

    private static final String TRANSACTION_SELECT = """
            SELECT le.id,
                   le.entry_type,
                   le.direction,
                   le.amount,
                   le.balance_after,
                   -- Paid by alias: the sender sees the masked alias, the recipient sees the sender's name;
                   -- neither learns the other's email. Email-addressed transfers keep showing the email.
                   CASE
                       WHEN t.recipient_display IS NULL THEN cu.email
                       WHEN le.direction = 'DEBIT' THEN t.recipient_display
                       ELSE cu.full_name
                   END AS counterparty_email,
                   le.reference_id,
                   t.note,
                   le.created_at
            FROM ledger_entries le
            LEFT JOIN wallets cw ON cw.id = le.counterparty_wallet_id
            LEFT JOIN users cu ON cu.id = cw.user_id
            LEFT JOIN transfers t ON le.reference_type = 'TRANSFER' AND t.id = le.reference_id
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
                        INSERT INTO ledger_entries (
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
                        FROM ledger_entries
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
    public PagedResult<TransactionItem> findTransactions(
            UUID walletId, Instant from, Instant to, String entryType, int page, int size) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = buildTransactionFilter(walletId, from, to, entryType, params);

        String countSql = "SELECT COUNT(*) FROM ledger_entries le" + where;
        JdbcClient.StatementSpec countSpec = jdbcClient.sql(countSql);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            countSpec = countSpec.param(entry.getKey(), entry.getValue());
        }
        long totalElements = countSpec.query(Long.class).single();

        String dataSql =
                TRANSACTION_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit OFFSET :offset";

        JdbcClient.StatementSpec dataSpec = jdbcClient.sql(dataSql);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            dataSpec = dataSpec.param(entry.getKey(), entry.getValue());
        }
        List<TransactionItem> items = dataSpec.param("limit", size)
                .param("offset", (long) page * size)
                .query(this::mapTransactionItem)
                .list();

        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PagedResult<>(items, page, size, totalElements, totalPages);
    }

    @Override
    public List<TransactionItem> findTransactionsBefore(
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
                jdbcClient.sql(TRANSACTION_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.param(entry.getKey(), entry.getValue());
        }
        return spec.param("limit", limit).query(this::mapTransactionItem).list();
    }

    @Override
    public int streamTransactions(
            UUID walletId,
            Instant from,
            Instant to,
            String entryType,
            int maxRows,
            Consumer<TransactionItem> consumer) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = buildTransactionFilter(walletId, from, to, entryType, params);
        String sql = TRANSACTION_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit";

        JdbcClient.StatementSpec spec = jdbcClient.sql(sql);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.param(entry.getKey(), entry.getValue());
        }
        int[] count = {0};
        // RowCallbackHandler hands rows over one at a time instead of building a List.
        spec.param("limit", maxRows).query((ResultSet rs) -> {
            consumer.accept(mapTransactionItem(rs, count[0]));
            count[0]++;
        });
        return count[0];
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

    private TransactionItem mapTransactionItem(ResultSet rs, int rowNum) throws SQLException {
        return new TransactionItem(
                rs.getObject("id", UUID.class),
                rs.getString("entry_type"),
                rs.getString("direction"),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("balance_after"),
                rs.getString("counterparty_email"),
                rs.getObject("reference_id", UUID.class),
                rs.getString("note"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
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
