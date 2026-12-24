package com.example.wallet.recipient.adapter.out.persistence;

import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.application.port.out.PaymentAliasRepository;
import com.example.wallet.recipient.domain.exception.AliasAlreadyLinkedException;
import com.example.wallet.recipient.domain.model.PaymentAlias;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPaymentAliasRepository implements PaymentAliasRepository {

    private static final String COLUMNS = "id, wallet_id, alias_type, bank_code, alias_value, created_at";

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    public JdbcPaymentAliasRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public PaymentAlias insert(UUID walletId, RecipientRef ref) {
        try {
            return jdbcClient
                    .sql("INSERT INTO recipient.payment_aliases"
                            + " (wallet_id, alias_type, bank_code, alias_value, alias_value_index)"
                            + " VALUES (:walletId, :type, :bankCode, :value, :index) RETURNING " + COLUMNS)
                    .param("walletId", walletId)
                    .param("type", ref.type().name())
                    .param("bankCode", ref.bankCode(), Types.CHAR)
                    .param("value", cipher.encrypt(ref.value()))
                    .param("index", cipher.index(ref.value()))
                    .query(this::map)
                    .single();
        } catch (DuplicateKeyException ex) {
            throw new AliasAlreadyLinkedException();
        }
    }

    @Override
    public List<PaymentAlias> findByWallet(UUID walletId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS
                        + " FROM recipient.payment_aliases WHERE wallet_id = :walletId ORDER BY created_at")
                .param("walletId", walletId)
                .query(this::map)
                .list();
    }

    @Override
    public int countByWallet(UUID walletId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM recipient.payment_aliases WHERE wallet_id = :walletId")
                .param("walletId", walletId)
                .query(Integer.class)
                .single();
    }

    @Override
    public Optional<PaymentAlias> findByRef(RecipientRef ref) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM recipient.payment_aliases"
                        + " WHERE alias_type = :type AND bank_code IS NOT DISTINCT FROM CAST(:bankCode AS CHAR(3))"
                        + " AND alias_value_index = :index")
                .param("type", ref.type().name())
                .param("bankCode", ref.bankCode(), Types.CHAR)
                .param("index", cipher.index(ref.value()))
                .query(this::map)
                .optional();
    }

    @Override
    public boolean delete(UUID walletId, UUID aliasId) {
        return jdbcClient
                        .sql("DELETE FROM recipient.payment_aliases WHERE id = :id AND wallet_id = :walletId")
                        .param("id", aliasId)
                        .param("walletId", walletId)
                        .update()
                > 0;
    }

    private PaymentAlias map(ResultSet rs, int rowNum) throws SQLException {
        String bankCode = rs.getString("bank_code");
        RecipientRef ref = new RecipientRef(
                RecipientRef.Type.valueOf(rs.getString("alias_type")),
                bankCode == null ? null : bankCode.trim(),
                cipher.decrypt(rs.getString("alias_value")));
        return new PaymentAlias(
                rs.getObject("id", UUID.class),
                rs.getObject("wallet_id", UUID.class),
                ref,
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
