package com.example.wallet.payment.adapter.out.persistence;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.payment.application.port.out.TopupRepository;
import com.example.wallet.payment.domain.model.Topup;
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
public class JdbcTopupRepository implements TopupRepository {

    private final JdbcClient jdbcClient;

    public JdbcTopupRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<Topup> findByWalletIdAndIdempotencyKey(UUID walletId, String idempotencyKey) {
        return jdbcClient
                .sql("""
                        SELECT id, wallet_id, idempotency_key, request_hash, amount, status, created_at
                        FROM payment.topups
                        WHERE wallet_id = :walletId AND idempotency_key = :idempotencyKey
                        """)
                .param("walletId", walletId)
                .param("idempotencyKey", idempotencyKey)
                .query(this::mapTopup)
                .optional();
    }

    @Override
    public Topup insert(UUID walletId, String idempotencyKey, String requestHash, BigDecimal amount) {
        return jdbcClient
                .sql("""
                        INSERT INTO payment.topups (wallet_id, idempotency_key, request_hash, amount)
                        VALUES (:walletId, :idempotencyKey, :requestHash, :amount)
                        RETURNING id, wallet_id, idempotency_key, request_hash, amount, status, created_at
                        """)
                .param("walletId", walletId)
                .param("idempotencyKey", idempotencyKey)
                .param("requestHash", requestHash)
                .param("amount", amount)
                .query(this::mapTopup)
                .single();
    }

    @Override
    public List<Movement> findMovementsAfter(UUID afterId, int limit) {
        return jdbcClient
                .sql("""
                        SELECT id, amount, NULL::uuid AS debit_wallet_id, wallet_id AS credit_wallet_id
                        FROM payment.topups
                        WHERE (:afterId::uuid IS NULL OR id > :afterId::uuid)
                        ORDER BY id
                        LIMIT :limit
                        """)
                .param("afterId", afterId, Types.OTHER)
                .param("limit", limit)
                .query(JdbcTopupRepository::mapMovement)
                .list();
    }

    private static Movement mapMovement(ResultSet rs, int rowNum) throws SQLException {
        return new Movement(
                rs.getObject("id", UUID.class),
                rs.getBigDecimal("amount"),
                rs.getObject("debit_wallet_id", UUID.class),
                rs.getObject("credit_wallet_id", UUID.class));
    }

    private Topup mapTopup(ResultSet rs, int rowNum) throws SQLException {
        return new Topup(
                rs.getObject("id", UUID.class),
                rs.getObject("wallet_id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getString("request_hash"),
                rs.getBigDecimal("amount"),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
