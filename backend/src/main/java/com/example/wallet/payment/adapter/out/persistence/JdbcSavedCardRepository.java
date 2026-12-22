package com.example.wallet.payment.adapter.out.persistence;

import com.example.wallet.payment.application.port.out.SavedCardRepository;
import com.example.wallet.payment.domain.model.SavedCard;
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
public class JdbcSavedCardRepository implements SavedCardRepository {

    private final JdbcClient jdbcClient;

    public JdbcSavedCardRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<SavedCard> findByUserId(UUID userId) {
        return jdbcClient.sql("""
                        SELECT id, user_id, card_token, brand, last4, exp_month, exp_year,
                               holder_name, nickname, created_at
                        FROM payment.saved_cards
                        WHERE user_id = :userId
                        ORDER BY created_at DESC, id DESC
                        """).param("userId", userId).query(this::mapRow).list();
    }

    @Override
    public Optional<SavedCard> findByIdAndUserId(UUID id, UUID userId) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, card_token, brand, last4, exp_month, exp_year,
                               holder_name, nickname, created_at
                        FROM payment.saved_cards
                        WHERE id = :id AND user_id = :userId
                        """)
                .param("id", id)
                .param("userId", userId)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public int countByUserId(UUID userId) {
        Integer count = jdbcClient
                .sql("SELECT COUNT(*) FROM payment.saved_cards WHERE user_id = :userId")
                .param("userId", userId)
                .query(Integer.class)
                .single();
        return count != null ? count : 0;
    }

    @Override
    public SavedCard insertOrFind(
            UUID userId,
            String cardToken,
            String brand,
            String last4,
            int expMonth,
            int expYear,
            String holderName,
            String nickname) {
        return jdbcClient
                .sql("""
                        INSERT INTO payment.saved_cards
                            (user_id, card_token, brand, last4, exp_month, exp_year, holder_name, nickname)
                        VALUES (:userId, :cardToken, :brand, :last4, :expMonth, :expYear, :holderName, :nickname)
                        ON CONFLICT ON CONSTRAINT saved_cards_user_card_unique
                        DO UPDATE SET
                            holder_name = EXCLUDED.holder_name,
                            nickname = COALESCE(EXCLUDED.nickname, saved_cards.nickname)
                        RETURNING id, user_id, card_token, brand, last4, exp_month, exp_year,
                                  holder_name, nickname, created_at
                        """)
                .param("userId", userId)
                .param("cardToken", cardToken)
                .param("brand", brand)
                .param("last4", last4)
                .param("expMonth", expMonth)
                .param("expYear", expYear)
                .param("holderName", holderName)
                .param("nickname", nickname, Types.VARCHAR)
                .query(this::mapRow)
                .single();
    }

    @Override
    public boolean delete(UUID id, UUID userId) {
        int deleted = jdbcClient
                .sql("DELETE FROM payment.saved_cards WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .update();
        return deleted > 0;
    }

    private SavedCard mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new SavedCard(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("card_token"),
                rs.getString("brand"),
                rs.getString("last4").trim(),
                rs.getInt("exp_month"),
                rs.getInt("exp_year"),
                rs.getString("holder_name"),
                rs.getString("nickname"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
