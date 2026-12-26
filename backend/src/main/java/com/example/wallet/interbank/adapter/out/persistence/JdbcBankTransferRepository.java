package com.example.wallet.interbank.adapter.out.persistence;

import com.example.wallet.interbank.application.port.out.BankTransferRepository;
import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.interbank.domain.model.BankTransfer.Status;
import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.TransferNotes.TransferNote;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcBankTransferRepository implements BankTransferRepository {

    private static final String COLUMNS = " id, wallet_id, user_id, request_hash, account_number, account_display,"
            + " amount, note, status, failure_reason, attempts, created_at, finished_at ";

    private final JdbcClient jdbcClient;
    private final PersonalDataCipher cipher;

    JdbcBankTransferRepository(JdbcClient jdbcClient, PersonalDataCipher cipher) {
        this.jdbcClient = jdbcClient;
        this.cipher = cipher;
    }

    @Override
    public BankTransfer insert(NewBankTransfer transfer) {
        return jdbcClient
                .sql("""
                        INSERT INTO interbank.bank_transfers
                            (wallet_id, user_id, idempotency_key, request_hash, account_number, account_display,
                             amount, note)
                        VALUES (:walletId, :userId, :key, :requestHash, :account, :display, :amount, :note)
                        RETURNING""" + COLUMNS)
                .param("walletId", transfer.walletId())
                .param("userId", transfer.userId())
                .param("key", transfer.idempotencyKey())
                .param("requestHash", transfer.requestHash())
                .param("account", cipher.encrypt(transfer.accountNumber()))
                .param("display", transfer.accountDisplay())
                .param("amount", transfer.amount())
                .param("note", transfer.note(), Types.VARCHAR)
                .query(this::map)
                .single();
    }

    @Override
    public Optional<BankTransfer> findByIdempotencyKey(UUID walletId, String idempotencyKey) {
        return jdbcClient
                .sql("SELECT" + COLUMNS + "FROM interbank.bank_transfers"
                        + " WHERE wallet_id = :walletId AND idempotency_key = :key")
                .param("walletId", walletId)
                .param("key", idempotencyKey)
                .query(this::map)
                .optional();
    }

    @Override
    public Optional<BankTransfer> findByIdAndUserId(UUID id, UUID userId) {
        return jdbcClient
                .sql("SELECT" + COLUMNS + "FROM interbank.bank_transfers WHERE id = :id AND user_id = :userId")
                .param("id", id)
                .param("userId", userId)
                .query(this::map)
                .optional();
    }

    @Override
    public List<BankTransfer> findRecent(UUID userId, int limit) {
        return jdbcClient
                .sql("SELECT" + COLUMNS + "FROM interbank.bank_transfers WHERE user_id = :userId"
                        + " ORDER BY created_at DESC, id DESC LIMIT :limit")
                .param("userId", userId)
                .param("limit", limit)
                .query(this::map)
                .list();
    }

    @Override
    public List<BankTransfer> claimDue(Instant now, Duration lease, int limit) {
        return jdbcClient
                .sql("""
                        UPDATE interbank.bank_transfers
                        SET next_attempt_at = :leasedUntil, attempts = attempts + 1
                        WHERE id IN (
                            SELECT id FROM interbank.bank_transfers
                            WHERE status = 'PENDING' AND next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        RETURNING""" + COLUMNS)
                .param("leasedUntil", utc(now.plus(lease)))
                .param("now", utc(now))
                .param("limit", limit)
                .query(this::map)
                .list();
    }

    @Override
    public void setNextAttempt(UUID id, Instant nextAttemptAt) {
        jdbcClient
                .sql("UPDATE interbank.bank_transfers SET next_attempt_at = :next"
                        + " WHERE id = :id AND status = 'PENDING'")
                .param("next", utc(nextAttemptAt))
                .param("id", id)
                .update();
    }

    @Override
    public boolean finish(UUID id, Status status, String failureReason, Instant finishedAt) {
        return jdbcClient
                        .sql("""
                                UPDATE interbank.bank_transfers
                                SET status = :status, failure_reason = :reason, finished_at = :finishedAt
                                WHERE id = :id AND status = 'PENDING'
                                """)
                        .param("status", status.name())
                        .param("reason", failureReason, Types.VARCHAR)
                        .param("finishedAt", utc(finishedAt))
                        .param("id", id)
                        .update()
                == 1;
    }

    @Override
    public void wake(UUID id, Instant now) {
        jdbcClient
                .sql("UPDATE interbank.bank_transfers SET next_attempt_at = :now"
                        + " WHERE id = :id AND status = 'PENDING' AND next_attempt_at > :now")
                .param("now", utc(now))
                .param("id", id)
                .update();
    }

    @Override
    public Optional<Instant> findOldestPending() {
        return jdbcClient
                .sql("SELECT created_at FROM interbank.bank_transfers WHERE status = 'PENDING'"
                        + " ORDER BY created_at LIMIT 1")
                .query((rs, rowNum) -> instant(rs, "created_at"))
                .optional();
    }

    @Override
    public BigDecimal sumSince(UUID walletId, Instant since) {
        return jdbcClient
                .sql("SELECT COALESCE(SUM(amount), 0) FROM interbank.bank_transfers"
                        + " WHERE wallet_id = :walletId AND created_at >= :since AND status <> 'REFUNDED'")
                .param("walletId", walletId)
                .param("since", utc(since))
                .query(BigDecimal.class)
                .single();
    }

    @Override
    public Map<UUID, BankTransfer> findByIds(Collection<UUID> ids) {
        return jdbcClient
                .sql("SELECT" + COLUMNS + "FROM interbank.bank_transfers WHERE id = ANY(:ids)")
                .param("ids", ids.toArray(UUID[]::new))
                .query(this::map)
                .stream()
                .collect(Collectors.toMap(BankTransfer::id, Function.identity()));
    }

    @Override
    public List<BankTransfer> findCompletedBetween(Instant from, Instant to) {
        return jdbcClient
                .sql("SELECT" + COLUMNS + "FROM interbank.bank_transfers"
                        + " WHERE status = 'COMPLETED' AND finished_at >= :from AND finished_at < :to ORDER BY id")
                .param("from", utc(from))
                .param("to", utc(to))
                .query(this::map)
                .list();
    }

    @Override
    public Map<UUID, TransferNote> findNotes(Collection<UUID> ids) {
        return findByIds(ids).values().stream()
                .collect(Collectors.toMap(
                        BankTransfer::id, transfer -> new TransferNote(transfer.note(), transfer.accountDisplay())));
    }

    @Override
    public List<Movement> findMovementsAfter(boolean refunds, UUID afterId, int limit) {
        return jdbcClient
                .sql("""
                        SELECT id, amount, wallet_id FROM interbank.bank_transfers
                        WHERE (CAST(:afterId AS uuid) IS NULL OR id > :afterId)
                          AND (NOT :refunds OR status = 'REFUNDED')
                        ORDER BY id LIMIT :limit
                        """)
                .param("afterId", afterId, Types.OTHER)
                .param("refunds", refunds)
                .param("limit", limit)
                .query((rs, rowNum) -> {
                    UUID wallet = rs.getObject("wallet_id", UUID.class);
                    return new Movement(
                            rs.getObject("id", UUID.class),
                            rs.getBigDecimal("amount"),
                            refunds ? null : wallet,
                            refunds ? wallet : null);
                })
                .list();
    }

    private BankTransfer map(ResultSet rs, int rowNum) throws SQLException {
        return new BankTransfer(
                rs.getObject("id", UUID.class),
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("request_hash"),
                cipher.decrypt(rs.getString("account_number")),
                rs.getString("account_display"),
                rs.getBigDecimal("amount"),
                rs.getString("note"),
                Status.valueOf(rs.getString("status")),
                rs.getString("failure_reason"),
                rs.getInt("attempts"),
                instant(rs, "created_at"),
                instant(rs, "finished_at"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
