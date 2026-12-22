package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.transfer.application.port.out.TransferReceiptRepository;
import com.example.wallet.transfer.domain.model.TransferReceiptRow;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTransferReceiptRepository implements TransferReceiptRepository {

    private final JdbcClient jdbcClient;

    public JdbcTransferReceiptRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<TransferReceiptRow> find(UUID transferId) {
        return jdbcClient
                .sql("""
                        SELECT t.id, t.status, t.amount, t.note, t.created_at,
                               t.recipient_display, t.recipient_type, t.recipient_bank_code, t.recipient_value,
                               sw.id AS sender_wallet_id, su.id AS sender_user_id, su.full_name AS sender_name,
                               rw.id AS recipient_wallet_id, ru.id AS recipient_user_id,
                               ru.full_name AS recipient_name, ru.email AS recipient_email
                        FROM transfers t
                        JOIN wallets sw ON sw.id = t.from_wallet_id
                        JOIN users su ON su.id = sw.user_id
                        JOIN wallets rw ON rw.id = t.to_wallet_id
                        JOIN users ru ON ru.id = rw.user_id
                        WHERE t.id = :id
                        """)
                .param("id", transferId)
                .query((rs, rowNum) -> {
                    String bankCode = rs.getString("recipient_bank_code");
                    return new TransferReceiptRow(
                            rs.getObject("id", UUID.class),
                            rs.getString("status"),
                            rs.getBigDecimal("amount"),
                            rs.getString("note"),
                            rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                            rs.getObject("sender_user_id", UUID.class),
                            rs.getString("sender_name"),
                            rs.getObject("sender_wallet_id", UUID.class),
                            rs.getObject("recipient_user_id", UUID.class),
                            rs.getString("recipient_name"),
                            rs.getString("recipient_email"),
                            rs.getObject("recipient_wallet_id", UUID.class),
                            rs.getString("recipient_display"),
                            rs.getString("recipient_type"),
                            bankCode == null ? null : bankCode.trim(),
                            rs.getString("recipient_value"));
                })
                .optional();
    }

    @Override
    public Optional<BigDecimal> balanceAfter(UUID transferId, UUID walletId) {
        return jdbcClient
                .sql("SELECT balance_after FROM ledger_entries"
                        + " WHERE reference_type = 'TRANSFER' AND reference_id = :id AND wallet_id = :walletId")
                .param("id", transferId)
                .param("walletId", walletId)
                .query(BigDecimal.class)
                .optional();
    }
}
