package com.example.wallet.recipient.adapter.out.persistence;

import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.application.port.out.SavedRecipientRepository;
import com.example.wallet.recipient.domain.model.SavedRecipient;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSavedRecipientRepository implements SavedRecipientRepository {

    private static final String COLUMNS =
            "id, owner_user_id, recipient_type, bank_code, recipient_value, nickname, created_at";

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    public JdbcSavedRecipientRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public SavedRecipient upsert(UUID ownerUserId, RecipientRef ref, String nickname) {
        return jdbcClient
                .sql("""
                        INSERT INTO recipient.saved_recipients
                            (owner_user_id, recipient_type, bank_code, recipient_value, recipient_value_index,
                             nickname)
                        VALUES (:owner, :type, :bankCode, :value, :index, :nickname)
                        ON CONFLICT ON CONSTRAINT saved_recipients_unique
                        DO UPDATE SET nickname = EXCLUDED.nickname
                        RETURNING """ + " " + COLUMNS)
                .param("owner", ownerUserId)
                .param("type", ref.type().name())
                .param("bankCode", ref.bankCode(), Types.CHAR)
                .param("value", cipher.encrypt(ref.value()))
                .param("index", cipher.index(ref.value()))
                .param("nickname", nickname)
                .query(this::map)
                .single();
    }

    @Override
    public List<SavedRecipient> findByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS
                        + " FROM recipient.saved_recipients WHERE owner_user_id = :owner"
                        + " ORDER BY created_at DESC, id DESC")
                .param("owner", ownerUserId)
                .query(this::map)
                .list();
    }

    /** The database cannot search inside encrypted numbers, so this filters the owner's list, which is short. */
    @Override
    public List<SavedRecipient> search(UUID ownerUserId, String query, String bankCode, int limit) {
        String text = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        String digits = text.replaceAll("\\D", "");
        String bank = bankCode == null ? "" : bankCode.strip();
        return findByOwner(ownerUserId).stream()
                .filter(saved -> bank.isEmpty() || bank.equals(saved.ref().bankCode()))
                .filter(saved -> text.isEmpty()
                        || saved.nickname().toLowerCase(Locale.ROOT).contains(text)
                        || (!digits.isEmpty() && saved.ref().value().contains(digits)))
                .sorted(Comparator.comparing(saved -> saved.nickname().toLowerCase(Locale.ROOT)))
                .limit(limit)
                .toList();
    }

    @Override
    public int countByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM recipient.saved_recipients WHERE owner_user_id = :owner")
                .param("owner", ownerUserId)
                .query(Integer.class)
                .single();
    }

    @Override
    public boolean delete(UUID ownerUserId, UUID id) {
        return jdbcClient
                        .sql("DELETE FROM recipient.saved_recipients WHERE id = :id AND owner_user_id = :owner")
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
                cipher.decrypt(rs.getString("recipient_value")));
        return new SavedRecipient(
                rs.getObject("id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                ref,
                rs.getString("nickname"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
