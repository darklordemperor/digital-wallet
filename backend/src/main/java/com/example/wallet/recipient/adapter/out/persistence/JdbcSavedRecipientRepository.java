package com.example.wallet.recipient.adapter.out.persistence;

import com.example.wallet.recipient.application.port.out.SavedRecipientRepository;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.recipient.domain.model.SavedRecipient;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSavedRecipientRepository implements SavedRecipientRepository {

    private static final String COLUMNS =
            "id, owner_user_id, recipient_type, bank_code, recipient_value, nickname, created_at";

    private final JdbcClient jdbcClient;

    public JdbcSavedRecipientRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public SavedRecipient upsert(UUID ownerUserId, RecipientRef ref, String nickname) {
        return jdbcClient
                .sql("""
                        INSERT INTO saved_recipients
                            (owner_user_id, recipient_type, bank_code, recipient_value, nickname)
                        VALUES (:owner, :type, :bankCode, :value, :nickname)
                        ON CONFLICT ON CONSTRAINT saved_recipients_unique
                        DO UPDATE SET nickname = EXCLUDED.nickname
                        RETURNING """ + " " + COLUMNS)
                .param("owner", ownerUserId)
                .param("type", ref.type().name())
                .param("bankCode", ref.bankCode(), Types.CHAR)
                .param("value", ref.value())
                .param("nickname", nickname)
                .query(this::map)
                .single();
    }

    @Override
    public List<SavedRecipient> findByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS
                        + " FROM saved_recipients WHERE owner_user_id = :owner ORDER BY created_at DESC, id DESC")
                .param("owner", ownerUserId)
                .query(this::map)
                .list();
    }

    @Override
    public List<SavedRecipient> search(UUID ownerUserId, String query, String bankCode, int limit) {
        String text = query == null ? "" : query.strip();
        String digits = text.replaceAll("\\D", "");
        return jdbcClient
                .sql("SELECT " + COLUMNS + """
                         FROM saved_recipients
                        WHERE owner_user_id = :owner
                          AND (:bank = '' OR bank_code = :bank)
                          AND (:text = ''
                               OR nickname ILIKE :textPattern ESCAPE '\\'
                               OR (:digits <> '' AND recipient_value LIKE :digitsPattern))
                        ORDER BY lower(nickname), created_at DESC, id DESC
                        LIMIT :limit
                        """)
                .param("owner", ownerUserId)
                .param("bank", bankCode == null ? "" : bankCode.strip())
                .param("text", text)
                .param("textPattern", "%" + escapeLike(text) + "%")
                .param("digits", digits)
                .param("digitsPattern", "%" + digits + "%")
                .param("limit", limit)
                .query(this::map)
                .list();
    }

    /** User input is matched literally: % and _ are not wildcards. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    public int countByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM saved_recipients WHERE owner_user_id = :owner")
                .param("owner", ownerUserId)
                .query(Integer.class)
                .single();
    }

    @Override
    public boolean delete(UUID ownerUserId, UUID id) {
        return jdbcClient
                        .sql("DELETE FROM saved_recipients WHERE id = :id AND owner_user_id = :owner")
                        .param("id", id)
                        .param("owner", ownerUserId)
                        .update()
                > 0;
    }

    private SavedRecipient map(ResultSet rs, int rowNum) throws SQLException {
        String bankCode = rs.getString("bank_code");
        RecipientRef ref = new RecipientRef(
                RecipientRef.Type.valueOf(rs.getString("recipient_type")),
                bankCode == null ? null : bankCode.trim(),
                rs.getString("recipient_value"));
        return new SavedRecipient(
                rs.getObject("id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                ref,
                rs.getString("nickname"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
