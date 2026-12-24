package com.example.wallet.scheduling.adapter.out.persistence;

import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.scheduling.application.port.out.ScheduledTransferRepository;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcScheduledTransferRepository implements ScheduledTransferRepository {

    private static final String COLUMNS = """
            id, owner_user_id, recipient_type, recipient_bank_code, recipient_value, amount, note, frequency,
            start_at, next_run_at, status,
            run_count, last_run_at, last_error_code, created_at, updated_at
            """;

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    public JdbcScheduledTransferRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public ScheduledTransfer insert(
            UUID ownerUserId,
            RecipientRef recipient,
            BigDecimal amount,
            String note,
            ScheduledTransfer.Frequency frequency,
            Instant startAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO scheduling.scheduled_transfers
                            (owner_user_id, recipient_type, recipient_bank_code, recipient_value, amount, note,
                             frequency,
                             start_at, next_run_at)
                        VALUES (:owner, :recipientType, :recipientBankCode, :recipient, :amount, :note,
                                :frequency, :startAt, :startAt)
                        RETURNING
                        """ + COLUMNS)
                .param("owner", ownerUserId)
                .param("recipientType", recipient.type().name())
                .param("recipientBankCode", recipient.bankCode(), Types.CHAR)
                .param("recipient", cipher.encrypt(recipient.value()))
                .param("amount", amount)
                .param("note", note, Types.VARCHAR)
                .param("frequency", frequency.name())
                .param("startAt", utc(startAt))
                .query(this::map)
                .single();
    }

    @Override
    public List<ScheduledTransfer> findByOwner(UUID ownerUserId, int limit) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + """
                         FROM scheduling.scheduled_transfers
                        WHERE owner_user_id = :owner
                        ORDER BY created_at DESC, id DESC
                        LIMIT :limit
                        """)
                .param("owner", ownerUserId)
                .param("limit", limit)
                .query(this::map)
                .list();
    }

    @Override
    public int countOpenByOwner(UUID ownerUserId) {
        return jdbcClient
                .sql("""
                        SELECT COUNT(*) FROM scheduling.scheduled_transfers
                        WHERE owner_user_id = :owner AND status IN ('ACTIVE', 'PAUSED')
                        """)
                .param("owner", ownerUserId)
                .query(Integer.class)
                .single();
    }

    @Override
    public Optional<ScheduledTransfer> findByIdAndOwnerForUpdate(UUID id, UUID ownerUserId) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + """
                         FROM scheduling.scheduled_transfers
                        WHERE id = :id AND owner_user_id = :owner
                        FOR UPDATE
                        """)
                .param("id", id)
                .param("owner", ownerUserId)
                .query(this::map)
                .optional();
    }

    @Override
    public List<UUID> findDueIds(Instant now, int limit) {
        return jdbcClient
                .sql("""
                        SELECT id FROM scheduling.scheduled_transfers
                        WHERE status = 'ACTIVE' AND next_run_at <= :now
                        ORDER BY next_run_at ASC
                        LIMIT :limit
                        """)
                .param("now", utc(now))
                .param("limit", limit)
                .query(UUID.class)
                .list();
    }

    @Override
    public Optional<ScheduledTransfer> lockIfDue(UUID id, Instant now) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + """
                         FROM scheduling.scheduled_transfers
                        WHERE id = :id AND status = 'ACTIVE' AND next_run_at <= :now
                        FOR UPDATE SKIP LOCKED
                        """)
                .param("id", id)
                .param("now", utc(now))
                .query(this::map)
                .optional();
    }

    @Override
    public void updateState(
            UUID id,
            ScheduledTransfer.Status status,
            Instant nextRunAt,
            int runCount,
            Instant lastRunAt,
            String lastErrorCode) {
        jdbcClient
                .sql("""
                        UPDATE scheduling.scheduled_transfers
                        SET status = :status, next_run_at = :nextRunAt, run_count = :runCount,
                            last_run_at = :lastRunAt, last_error_code = :lastErrorCode, updated_at = NOW()
                        WHERE id = :id
                        """)
                .param("status", status.name())
                .param("nextRunAt", utc(nextRunAt), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("runCount", runCount)
                .param("lastRunAt", utc(lastRunAt), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("lastErrorCode", lastErrorCode, Types.VARCHAR)
                .param("id", id)
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private RecipientRef recipient(ResultSet rs) throws SQLException {
        String bankCode = rs.getString("recipient_bank_code");
        return new RecipientRef(
                RecipientRef.Type.valueOf(rs.getString("recipient_type")),
                bankCode == null ? null : bankCode.trim(),
                cipher.decrypt(rs.getString("recipient_value")));
    }

    private ScheduledTransfer map(ResultSet rs, int rowNum) throws SQLException {
        return new ScheduledTransfer(
                rs.getObject("id", UUID.class),
                rs.getObject("owner_user_id", UUID.class),
                recipient(rs),
                rs.getBigDecimal("amount"),
                rs.getString("note"),
                ScheduledTransfer.Frequency.valueOf(rs.getString("frequency")),
                instant(rs, "start_at"),
                instant(rs, "next_run_at"),
                ScheduledTransfer.Status.valueOf(rs.getString("status")),
                rs.getInt("run_count"),
                instant(rs, "last_run_at"),
                rs.getString("last_error_code"),
                instant(rs, "created_at"),
                instant(rs, "updated_at"));
    }
}
