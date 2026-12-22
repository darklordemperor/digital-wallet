package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.transfer.application.port.out.FavoriteTransferRepository;
import com.example.wallet.transfer.domain.model.FavoriteTransfer;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcFavoriteTransferRepository implements FavoriteTransferRepository {

    private static final String COLUMNS = "id, owner_user_id, recipient_type, bank_code, recipient_value,"
            + " recipient_name, amount, note, nickname, created_at";

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    public JdbcFavoriteTransferRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public FavoriteTransfer insert(
            UUID ownerUserId,
            RecipientRef recipient,
            String recipientName,
            BigDecimal amount,
            String note,
            String nickname) {
        return jdbcClient
                .sql("""
                        INSERT INTO transfer.favorite_transfers
                            (owner_user_id, recipient_type, bank_code, recipient_value, recipient_name, amount, note,
                             nickname)
                        VALUES (:owner, :type, :bankCode, :value, :name, :amount, :note, :nickname)
                        RETURNING """ + " " + COLUMNS)
                .param("owner", ownerUserId)
                .param("type", recipient.type().name())
                .param("bankCode", recipient.bankCode(), Types.CHAR)
                .param("value", cipher.encrypt(recipient.value()))
                .param("name", recipientName)
                .param("amount", amount)
                .param("note", note, Types.VARCHAR)
                .param("nickname", nickname)
                .query(this::map)
                .single();
    }

    @Override
    public List<FavoriteTransfer> findByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM transfer.favorite_transfers WHERE owner_user_id = :owner"
                        + " ORDER BY created_at DESC, id DESC")
                .param("owner", ownerUserId)
                .query(this::map)
                .list();
    }

    @Override
    public int countByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM transfer.favorite_transfers WHERE owner_user_id = :owner")
                .param("owner", ownerUserId)
                .query(Integer.class)
                .single();
    }

    @Override
    public boolean delete(UUID ownerUserId, UUID id) {
        return jdbcClient
                        .sql("DELETE FROM transfer.favorite_transfers WHERE id = :id AND owner_user_id = :owner")
                        .param("id", id)
                        .param("owner", ownerUserId)
                        .update()
                > 0;
    }

    private FavoriteTransfer map(ResultSet rs, int rowNum) throws SQLException {
        String bankCode = rs.getString("bank_code");
        return new FavoriteTransfer(
                rs.getObject("id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                new RecipientRef(
                        RecipientRef.Type.valueOf(rs.getString("recipient_type")),
                        bankCode == null ? null : bankCode.trim(),
                        cipher.decrypt(rs.getString("recipient_value"))),
                rs.getString("recipient_name"),
                rs.getBigDecimal("amount"),
                rs.getString("note"),
                rs.getString("nickname"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
