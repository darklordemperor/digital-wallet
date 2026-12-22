package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.transfer.api.TransferReversal;
import com.example.wallet.transfer.application.port.out.TransferReversalRepository;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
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
                .sql("SELECT " + COLUMNS + " FROM transfer.transfer_reversals"
                        + " WHERE admin_user_id = :admin AND idempotency_key = :key")
                .param("admin", adminUserId)
                .param("key", idempotencyKey)
                .query(this::map)
                .optional();
    }

    @Override
    public Optional<TransferReversal> findByTransferId(UUID transferId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM transfer.transfer_reversals WHERE transfer_id = :transferId")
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
                        INSERT INTO transfer.transfer_reversals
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

    @Override
    public List<Movement> findMovementsAfter(UUID afterId, int limit) {
        return jdbcClient
                .sql("""
                        SELECT r.id, r.amount, t.to_wallet_id AS debit_wallet_id, t.from_wallet_id AS credit_wallet_id
                        FROM transfer.transfer_reversals r
                        JOIN transfer.transfers t ON t.id = r.transfer_id
                        WHERE (:afterId::uuid IS NULL OR r.id > :afterId::uuid)
                        ORDER BY r.id
                        LIMIT :limit
                        """)
                .param("afterId", afterId, Types.OTHER)
                .param("limit", limit)
                .query(JdbcTransferReversalRepository::mapMovement)
                .list();
    }

    @Override
    public long countStatusMismatches() {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM transfer.transfers t
                        WHERE (t.status = 'REVERSED')
                              <> EXISTS (SELECT 1 FROM transfer.transfer_reversals r WHERE r.transfer_id = t.id)
                        """).query(Long.class).single();
    }

    private static Movement mapMovement(ResultSet rs, int rowNum) throws SQLException {
        return new Movement(
                rs.getObject("id", UUID.class),
                rs.getBigDecimal("amount"),
                rs.getObject("debit_wallet_id", UUID.class),
                rs.getObject("credit_wallet_id", UUID.class));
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
