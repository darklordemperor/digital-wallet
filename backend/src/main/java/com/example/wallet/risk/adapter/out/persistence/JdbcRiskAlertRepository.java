package com.example.wallet.risk.adapter.out.persistence;

import com.example.wallet.risk.application.port.out.RiskAlertRepository;
import com.example.wallet.risk.domain.model.RiskAlert;
import com.example.wallet.shared.domain.model.PagedResult;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRiskAlertRepository implements RiskAlertRepository {

    private static final String SELECT = """
            SELECT ra.id, ra.user_id, u.email AS user_email, ra.wallet_id, ra.transfer_id,
                   ra.rule_code, ra.severity, ra.summary, ra.status, ra.resolved_by,
                   ra.resolved_at, ra.created_at
            FROM risk_alerts ra
            JOIN users u ON u.id = ra.user_id
            """;

    private final JdbcClient jdbcClient;

    public JdbcRiskAlertRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void insert(UUID userId, UUID walletId, UUID transferId, String ruleCode, String severity, String summary) {
        jdbcClient
                .sql("""
                        INSERT INTO risk_alerts (user_id, wallet_id, transfer_id, rule_code, severity, summary)
                        VALUES (:userId, :walletId, :transferId, :ruleCode, :severity, :summary)
                        """)
                .param("userId", userId)
                .param("walletId", walletId)
                .param("transferId", transferId)
                .param("ruleCode", ruleCode)
                .param("severity", severity)
                .param("summary", summary)
                .update();
    }

    @Override
    public long countTransfersBetween(UUID fromWalletId, Instant from, Instant to) {
        // Uses idx on transfers(from_wallet_id, created_at) from V6.
        Long count = jdbcClient
                .sql("""
                        SELECT COUNT(*) FROM transfers
                        WHERE from_wallet_id = :walletId AND created_at >= :from AND created_at <= :to
                        """)
                .param("walletId", fromWalletId)
                .param("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .param("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                .query(Long.class)
                .single();
        return count != null ? count : 0L;
    }

    @Override
    public Optional<RiskAlert> findById(UUID id) {
        return jdbcClient
                .sql(SELECT + " WHERE ra.id = :id")
                .param("id", id)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public RiskAlert resolve(UUID id, String status, UUID resolvedBy) {
        jdbcClient
                .sql("""
                        UPDATE risk_alerts
                        SET status = :status, resolved_by = :resolvedBy, resolved_at = NOW()
                        WHERE id = :id
                        """)
                .param("id", id)
                .param("status", status)
                .param("resolvedBy", resolvedBy)
                .update();
        return findById(id).orElseThrow();
    }

    @Override
    public PagedResult<RiskAlert> findByStatus(String status, int page, int size) {
        boolean filterStatus = status != null && !status.isBlank();
        String where = filterStatus ? " WHERE ra.status = :status" : "";
        var countSpec = jdbcClient.sql("SELECT COUNT(*) FROM risk_alerts ra" + where);
        var dataSpec =
                jdbcClient.sql(SELECT + where + " ORDER BY ra.created_at DESC, ra.id DESC LIMIT :limit OFFSET :offset");
        if (filterStatus) {
            countSpec = countSpec.param("status", status);
            dataSpec = dataSpec.param("status", status);
        }
        long total = countSpec.query(Long.class).single();
        List<RiskAlert> items = dataSpec.param("limit", size)
                .param("offset", (long) page * size)
                .query(this::mapRow)
                .list();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PagedResult<>(items, page, size, total, totalPages);
    }

    private RiskAlert mapRow(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime resolvedAt = rs.getObject("resolved_at", OffsetDateTime.class);
        return new RiskAlert(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("user_email"),
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("transfer_id", UUID.class),
                rs.getString("rule_code"),
                rs.getString("severity"),
                rs.getString("summary"),
                rs.getString("status"),
                rs.getObject("resolved_by", UUID.class),
                resolvedAt != null ? resolvedAt.toInstant() : null,
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
