package com.example.wallet.adapter.out.persistence;

import com.example.wallet.application.port.out.TransferRepository;
import com.example.wallet.domain.model.Transfer;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTransferRepository implements TransferRepository {

    private final JdbcClient jdbcClient;

    public JdbcTransferRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<Transfer> findByFromWalletIdAndIdempotencyKey(UUID fromWalletId, String idempotencyKey) {
        return jdbcClient
                .sql("""
                        SELECT id, from_wallet_id, to_wallet_id, idempotency_key, request_hash,
                               amount, note, status, created_at
                        FROM transfers
                        WHERE from_wallet_id = :fromWalletId AND idempotency_key = :idempotencyKey
                        """)
                .param("fromWalletId", fromWalletId)
                .param("idempotencyKey", idempotencyKey)
                .query(this::mapTransfer)
                .optional();
    }

    @Override
    public Transfer insert(
            UUID fromWalletId,
            UUID toWalletId,
            String idempotencyKey,
            String requestHash,
            BigDecimal amount,
            String note) {
        return jdbcClient
                .sql("""
                        INSERT INTO transfers (
                            from_wallet_id,
                            to_wallet_id,
                            idempotency_key,
                            request_hash,
                            amount,
                            note
                        )
                        VALUES (
                            :fromWalletId,
                            :toWalletId,
                            :idempotencyKey,
                            :requestHash,
                            :amount,
                            :note
                        )
                        RETURNING id, from_wallet_id, to_wallet_id, idempotency_key, request_hash,
                                  amount, note, status, created_at
                        """)
                .param("fromWalletId", fromWalletId)
                .param("toWalletId", toWalletId)
                .param("idempotencyKey", idempotencyKey)
                .param("requestHash", requestHash)
                .param("amount", amount)
                .param("note", note, Types.VARCHAR)
                .query(this::mapTransfer)
                .single();
    }

    private Transfer mapTransfer(ResultSet rs, int rowNum) throws SQLException {
        return new Transfer(
                rs.getObject("id", UUID.class),
                rs.getObject("from_wallet_id", UUID.class),
                rs.getObject("to_wallet_id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getString("request_hash"),
                rs.getBigDecimal("amount"),
                rs.getString("note"),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
