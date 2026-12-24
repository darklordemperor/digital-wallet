package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.TransferNotes.TransferNote;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import com.example.wallet.transfer.domain.model.Transfer;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTransferRepository implements TransferRepository {

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    public JdbcTransferRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public Optional<Transfer> findByFromWalletIdAndIdempotencyKey(UUID fromWalletId, String idempotencyKey) {
        return jdbcClient
                .sql("""
                        SELECT id, from_wallet_id, to_wallet_id, idempotency_key, request_hash,
                               amount, note, status, created_at
                        FROM transfer.transfers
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
            String note,
            String recipientDisplay,
            RecipientRef recipientRef) {
        return jdbcClient
                .sql("""
                        INSERT INTO transfer.transfers (
                            from_wallet_id,
                            to_wallet_id,
                            idempotency_key,
                            request_hash,
                            amount,
                            note,
                            recipient_display,
                            recipient_type,
                            recipient_bank_code,
                            recipient_value
                        )
                        VALUES (
                            :fromWalletId,
                            :toWalletId,
                            :idempotencyKey,
                            :requestHash,
                            :amount,
                            :note,
                            :recipientDisplay,
                            :recipientType,
                            :recipientBankCode,
                            :recipientValue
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
                .param("recipientDisplay", recipientDisplay, Types.VARCHAR)
                .param("recipientType", recipientRef.type().name())
                .param("recipientBankCode", recipientRef.bankCode(), Types.CHAR)
                .param("recipientValue", cipher.encrypt(recipientRef.value()))
                .query(this::mapTransfer)
                .single();
    }

    @Override
    public Optional<Transfer> findById(UUID transferId) {
        return jdbcClient
                .sql("""
                        SELECT id, from_wallet_id, to_wallet_id, idempotency_key, request_hash,
                               amount, note, status, created_at
                        FROM transfer.transfers
                        WHERE id = :id
                        """)
                .param("id", transferId)
                .query(this::mapTransfer)
                .optional();
    }

    @Override
    public void markReversed(UUID transferId) {
        jdbcClient
                .sql("UPDATE transfer.transfers SET status = 'REVERSED' WHERE id = :id AND status = 'COMPLETED'")
                .param("id", transferId)
                .update();
    }

    @Override
    public BigDecimal sumOutgoingSince(UUID fromWalletId, Instant since) {
        // Reversed transfers gave the money back, so they no longer use up the sender's daily limit.
        return jdbcClient
                .sql("""
                        SELECT COALESCE(SUM(amount), 0)
                        FROM transfer.transfers
                        WHERE from_wallet_id = :fromWalletId AND created_at >= :since AND status = 'COMPLETED'
                        """)
                .param("fromWalletId", fromWalletId)
                .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
                .query(BigDecimal.class)
                .single();
    }

    @Override
    public long countSentBetween(UUID fromWalletId, Instant from, Instant to) {
        // Uses idx_transfers_from_wallet_created.
        return jdbcClient
                .sql("""
                        SELECT COUNT(*)
                        FROM transfer.transfers
                        WHERE from_wallet_id = :walletId AND created_at >= :from AND created_at <= :to
                        """)
                .param("walletId", fromWalletId)
                .param("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .param("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                .query(Long.class)
                .single();
    }

    @Override
    public List<Movement> findMovementsAfter(UUID afterId, int limit) {
        return jdbcClient
                .sql("""
                        SELECT id, amount, from_wallet_id AS debit_wallet_id, to_wallet_id AS credit_wallet_id
                        FROM transfer.transfers
                        WHERE (:afterId::uuid IS NULL OR id > :afterId::uuid)
                        ORDER BY id
                        LIMIT :limit
                        """)
                .param("afterId", afterId, Types.OTHER)
                .param("limit", limit)
                .query(JdbcTransferRepository::mapMovement)
                .list();
    }

    @Override
    public Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds) {
        Map<UUID, TransferNote> notes = new HashMap<>();
        jdbcClient
                .sql("SELECT id, note, recipient_display FROM transfer.transfers WHERE id IN (:ids)")
                .param("ids", transferIds)
                .query((ResultSet rs) -> {
                    notes.put(
                            rs.getObject("id", UUID.class),
                            new TransferNote(rs.getString("note"), rs.getString("recipient_display")));
                });
        return notes;
    }

    private static Movement mapMovement(ResultSet rs, int rowNum) throws SQLException {
        return new Movement(
                rs.getObject("id", UUID.class),
                rs.getBigDecimal("amount"),
                rs.getObject("debit_wallet_id", UUID.class),
                rs.getObject("credit_wallet_id", UUID.class));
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
