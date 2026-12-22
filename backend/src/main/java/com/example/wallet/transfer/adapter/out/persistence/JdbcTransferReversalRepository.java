package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.transfer.application.port.out.TransferReversalRepository;
import com.example.wallet.transfer.domain.model.TransferReversal;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTransferReversalRepository implements TransferReversalRepository {

    private static final String COLUMNS =
            "id, transfer_id, admin_user_id, idempotency_key, request_hash, amount, reason, created_at";

    private final JdbcClient jdbcClient;

    public JdbcTransferReversalRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<TransferReversal> findByIdempotencyKey(UUID adminUserId, String idempotencyKey) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM transfer_reversals"
                        + " WHERE admin_user_id = :admin AND idempotency_key = :key")
                .param("admin", adminUserId)
                .param("key", idempotencyKey)
                .query(this::map)
                .optional();
    }

    @Override
    public Optional<TransferReversal> findByTransferId(UUID transferId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM transfer_reversals WHERE transfer_id = :transferId")
                .param("transferId", transferId)
                .query(this::map)
                .optional();
    }

    @Override
    public TransferReversal insert(
            UUID transferId,
            UUID adminUserId,
            String idempotencyKey,
            String requestHash,
            BigDecimal amount,
            String reason) {
        return jdbcClient
                .sql("""
                        INSERT INTO transfer_reversals
                            (transfer_id, admin_user_id, idempotency_key, request_hash, amount, reason)
                        VALUES (:transferId, :admin, :key, :hash, :amount, :reason)
                        RETURNING """ + " " + COLUMNS)
                .param("transferId", transferId)
                .param("admin", adminUserId)
                .param("key", idempotencyKey)
                .param("hash", requestHash)
                .param("amount", amount)
                .param("reason", reason)
                .query(this::map)
                .single();
    }

    private TransferReversal map(ResultSet rs, int rowNum) throws SQLException {
        return new TransferReversal(
                rs.getObject("id", UUID.class),
                rs.getObject("transfer_id", UUID.class),
                rs.getObject("admin_user_id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getString("request_hash"),
                rs.getBigDecimal("amount"),
                rs.getString("reason"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
