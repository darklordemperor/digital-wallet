package com.example.wallet.payment.adapter.out.persistence;

import com.example.wallet.payment.application.port.out.CardTopupIntentRepository;
import com.example.wallet.payment.domain.model.CardTopupIntent;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCardTopupIntentRepository implements CardTopupIntentRepository {

    private static final String COLUMNS = """
            id, wallet_id, user_id, idempotency_key, request_hash, amount,
            card_brand, card_last4, exp_month, exp_year, holder_name, save_card, card_nickname,
            otp_hash, otp_ref, otp_attempts, expires_at, status, provider_event_id,
            failure_reason, topup_id, created_at, updated_at
            """;

    private final JdbcClient jdbcClient;

    public JdbcCardTopupIntentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<CardTopupIntent> findByWalletIdAndIdempotencyKey(UUID walletId, String idempotencyKey) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM payment.card_topup_intents"
                        + " WHERE wallet_id = :walletId AND idempotency_key = :key")
                .param("walletId", walletId)
                .param("key", idempotencyKey)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public Optional<CardTopupIntent> findByIdAndUserId(UUID id, UUID userId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM payment.card_topup_intents WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public Optional<CardTopupIntent> findByIdForUpdate(UUID id) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM payment.card_topup_intents WHERE id = :id FOR UPDATE")
                .param("id", id)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public CardTopupIntent insert(
            UUID walletId,
            UUID userId,
            String idempotencyKey,
            String requestHash,
            BigDecimal amount,
            String cardBrand,
            String cardLast4,
            int expMonth,
            int expYear,
            String holderName,
            boolean saveCard,
            String cardNickname,
            String otpHash,
            String otpRef,
            Instant expiresAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO payment.card_topup_intents (
                            wallet_id, user_id, idempotency_key, request_hash, amount,
                            card_brand, card_last4, exp_month, exp_year, holder_name,
                            save_card, card_nickname, otp_hash, otp_ref, expires_at
                        )
                        VALUES (
                            :walletId, :userId, :key, :hash, :amount,
                            :cardBrand, :cardLast4, :expMonth, :expYear, :holderName,
                            :saveCard, :cardNickname, :otpHash, :otpRef, :expiresAt
                        )
                        RETURNING
                        """ + COLUMNS)
                .param("walletId", walletId)
                .param("userId", userId)
                .param("key", idempotencyKey)
                .param("hash", requestHash)
                .param("amount", amount)
                .param("cardBrand", cardBrand)
                .param("cardLast4", cardLast4)
                .param("expMonth", expMonth)
                .param("expYear", expYear)
                .param("holderName", holderName)
                .param("saveCard", saveCard)
                .param("cardNickname", cardNickname, Types.VARCHAR)
                .param("otpHash", otpHash)
                .param("otpRef", otpRef)
                .param("expiresAt", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
                .query(this::mapRow)
                .single();
    }

    @Override
    public int incrementOtpAttempts(UUID id) {
        Integer attempts =
                jdbcClient.sql("""
                        UPDATE payment.card_topup_intents
                        SET otp_attempts = otp_attempts + 1, updated_at = NOW()
                        WHERE id = :id
                        RETURNING otp_attempts
                        """).param("id", id).query(Integer.class).single();
        return attempts != null ? attempts : 0;
    }

    @Override
    public CardTopupIntent markSucceeded(UUID id, String providerEventId, UUID topupId) {
        return jdbcClient
                .sql("""
                        UPDATE payment.card_topup_intents
                        SET status = 'SUCCEEDED',
                            provider_event_id = :eventId,
                            topup_id = :topupId,
                            failure_reason = NULL,
                            updated_at = NOW()
                        WHERE id = :id
                        RETURNING
                        """ + COLUMNS)
                .param("id", id)
                .param("eventId", providerEventId)
                .param("topupId", topupId)
                .query(this::mapRow)
                .single();
    }

    @Override
    public CardTopupIntent markFailed(UUID id, String providerEventId, String failureReason) {
        return jdbcClient
                .sql("""
                        UPDATE payment.card_topup_intents
                        SET status = 'FAILED',
                            provider_event_id = :eventId,
                            failure_reason = :reason,
                            updated_at = NOW()
                        WHERE id = :id
                        RETURNING
                        """ + COLUMNS)
                .param("id", id)
                .param("eventId", providerEventId, Types.VARCHAR)
                .param("reason", failureReason, Types.VARCHAR)
                .query(this::mapRow)
                .single();
    }

    @Override
    public CardTopupIntent markExpired(UUID id) {
        return jdbcClient.sql("""
                        UPDATE payment.card_topup_intents
                        SET status = 'EXPIRED', updated_at = NOW()
                        WHERE id = :id
                        RETURNING
                        """ + COLUMNS).param("id", id).query(this::mapRow).single();
    }

    private CardTopupIntent mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new CardTopupIntent(
                rs.getObject("id", UUID.class),
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getString("request_hash"),
                rs.getBigDecimal("amount"),
                rs.getString("card_brand"),
                rs.getString("card_last4").trim(),
                rs.getInt("exp_month"),
                rs.getInt("exp_year"),
                rs.getString("holder_name"),
                rs.getBoolean("save_card"),
                rs.getString("card_nickname"),
                rs.getString("otp_hash"),
                rs.getString("otp_ref"),
                rs.getInt("otp_attempts"),
                rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
                rs.getString("status"),
                rs.getString("provider_event_id"),
                rs.getString("failure_reason"),
                rs.getObject("topup_id", UUID.class),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
