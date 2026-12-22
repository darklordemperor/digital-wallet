package com.example.wallet.admin.adapter.out.persistence;

import com.example.wallet.admin.application.port.out.AdminQueryRepository;
import com.example.wallet.admin.domain.model.AdminTransactionView;
import com.example.wallet.admin.domain.model.AdminWalletView;
import com.example.wallet.admin.domain.model.AuditLogView;
import com.example.wallet.shared.domain.model.PagedResult;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAdminQueryRepository implements AdminQueryRepository {

    private final JdbcClient jdbcClient;

    public JdbcAdminQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public PagedResult<AdminWalletView> findWallets(String emailContains, String status, int page, int size) {
        // Admin accounts are monitoring-only operators and are excluded from customer wallets.
        StringBuilder where = new StringBuilder(" WHERE u.role = 'USER'");
        Map<String, Object> params = new LinkedHashMap<>();
        if (emailContains != null) {
            // Escape LIKE wildcards so the search term is matched literally.
            where.append(" AND u.email LIKE :email ESCAPE '\\'");
            params.put("email", "%" + escapeLike(emailContains) + "%");
        }
        if (status != null) {
            where.append(" AND w.status = :status");
            params.put("status", status);
        }
        String from = " FROM ledger.wallets w JOIN identity.users u ON u.id = w.user_id";
        String select = """
                SELECT w.id AS wallet_id, u.id AS user_id, u.email, u.full_name, u.role,
                       w.balance, w.currency, w.status, w.daily_transfer_limit, w.updated_at
                """;
        return page(
                from + where,
                select + from + where + " ORDER BY u.email ASC, w.id ASC",
                params,
                page,
                size,
                this::mapWallet);
    }

    @Override
    public PagedResult<AuditLogView> findAuditLogs(
            String action, UUID entityId, Instant fromTs, Instant toTs, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (action != null) {
            where.append(" AND a.action = :action");
            params.put("action", action);
        }
        if (entityId != null) {
            where.append(" AND a.entity_id = :entityId");
            params.put("entityId", entityId);
        }
        if (fromTs != null) {
            where.append(" AND a.created_at >= :fromTs");
            params.put("fromTs", OffsetDateTime.ofInstant(fromTs, ZoneOffset.UTC));
        }
        if (toTs != null) {
            where.append(" AND a.created_at <= :toTs");
            params.put("toTs", OffsetDateTime.ofInstant(toTs, ZoneOffset.UTC));
        }
        String from = " FROM audit.audit_logs a LEFT JOIN identity.users u ON u.id = a.actor_user_id";
        String select = """
                SELECT a.id, a.actor_user_id, u.email AS actor_email, a.action, a.entity_type, a.entity_id,
                       a.request_id, a.metadata::text AS metadata, a.created_at
                """;
        return page(
                from + where,
                select + from + where + " ORDER BY a.created_at DESC, a.id DESC",
                params,
                page,
                size,
                this::mapAuditLog);
    }

    @Override
    public PagedResult<AdminTransactionView> findTransactions(
            String emailContains, String entryType, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE u.role = 'USER'");
        Map<String, Object> params = new LinkedHashMap<>();
        if (emailContains != null) {
            where.append(" AND (u.email LIKE :email ESCAPE '\\' OR cu.email LIKE :email ESCAPE '\\')");
            params.put("email", "%" + escapeLike(emailContains) + "%");
        }
        if (entryType != null) {
            where.append(" AND le.entry_type = :entryType");
            params.put("entryType", entryType);
        }
        String from = """
                 FROM ledger.ledger_entries le
                 JOIN ledger.wallets w ON w.id = le.wallet_id
                 JOIN identity.users u ON u.id = w.user_id
                 LEFT JOIN ledger.wallets cw ON cw.id = le.counterparty_wallet_id
                 LEFT JOIN identity.users cu ON cu.id = cw.user_id
                 LEFT JOIN transfer.transfers t ON le.reference_type = 'TRANSFER' AND t.id = le.reference_id
                """;
        String select = """
                SELECT le.id AS entry_id, le.reference_id, le.entry_type, le.direction,
                       u.email AS user_email, cu.email AS counterparty_email,
                       le.amount, le.balance_after, t.note, t.status AS transfer_status, le.created_at
                """;
        return page(
                from + where,
                select + from + where + " ORDER BY le.created_at DESC, le.id DESC",
                params,
                page,
                size,
                this::mapTransaction);
    }

    private AdminTransactionView mapTransaction(ResultSet rs, int rowNum) throws SQLException {
        return new AdminTransactionView(
                rs.getObject("entry_id", UUID.class),
                rs.getObject("reference_id", UUID.class),
                rs.getString("entry_type"),
                rs.getString("direction"),
                rs.getString("user_email"),
                rs.getString("counterparty_email"),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("balance_after"),
                rs.getString("note"),
                rs.getString("transfer_status"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }

    private <T> PagedResult<T> page(
            String fromAndWhere, String dataSql, Map<String, Object> params, int page, int size, RowMapper<T> mapper) {
        JdbcClient.StatementSpec countSpec = jdbcClient.sql("SELECT COUNT(*)" + fromAndWhere);
        JdbcClient.StatementSpec dataSpec = jdbcClient.sql(dataSql + " LIMIT :limit OFFSET :offset");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            countSpec = countSpec.param(entry.getKey(), entry.getValue());
            dataSpec = dataSpec.param(entry.getKey(), entry.getValue());
        }
        long total = countSpec.query(Long.class).single();
        List<T> items = dataSpec.param("limit", size)
                .param("offset", (long) page * size)
                .query(mapper)
                .list();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PagedResult<>(items, page, size, total, totalPages);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private AdminWalletView mapWallet(ResultSet rs, int rowNum) throws SQLException {
        return new AdminWalletView(
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("email"),
                rs.getString("full_name"),
                rs.getString("role"),
                rs.getBigDecimal("balance"),
                rs.getString("currency").trim(),
                rs.getString("status"),
                rs.getBigDecimal("daily_transfer_limit"),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    private AuditLogView mapAuditLog(ResultSet rs, int rowNum) throws SQLException {
        return new AuditLogView(
                rs.getObject("id", UUID.class),
                rs.getObject("actor_user_id", UUID.class),
                rs.getString("actor_email"),
                rs.getString("action"),
                rs.getString("entity_type"),
                rs.getObject("entity_id", UUID.class),
                rs.getString("request_id"),
                rs.getString("metadata"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
