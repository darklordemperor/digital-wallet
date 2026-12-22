package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.transfer.application.port.out.TransferReceiptRepository;
import com.example.wallet.transfer.domain.model.SentTransfer;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTransferReceiptRepository implements TransferReceiptRepository {

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    public JdbcTransferReceiptRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public Optional<SentTransfer> find(UUID transferId) {
        return jdbcClient
                .sql("""
                        SELECT id, from_wallet_id, to_wallet_id, status, amount, note, created_at,
                               recipient_display, recipient_type, recipient_bank_code, recipient_value
                        FROM transfer.transfers
                        WHERE id = :id
                        """)
                .param("id", transferId)
                .query((rs, rowNum) -> {
                    String bankCode = rs.getString("recipient_bank_code");
                    return new SentTransfer(
                            rs.getObject("id", UUID.class),
                            rs.getObject("from_wallet_id", UUID.class),
                            rs.getObject("to_wallet_id", UUID.class),
                            rs.getString("status"),
                            rs.getBigDecimal("amount"),
                            rs.getString("note"),
                            rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                            rs.getString("recipient_display"),
                            rs.getString("recipient_type"),
                            bankCode == null ? null : bankCode.trim(),
                            cipher.decrypt(rs.getString("recipient_value")));
                })
                .optional();
    }
}
