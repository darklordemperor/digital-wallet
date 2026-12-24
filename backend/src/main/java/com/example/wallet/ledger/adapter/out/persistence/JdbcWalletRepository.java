package com.example.wallet.ledger.adapter.out.persistence;

import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcWalletRepository implements WalletRepository {

    private final JdbcClient jdbcClient;

    private final ObservationRegistry observations;

    public JdbcWalletRepository(JdbcClient jdbcClient, ObservationRegistry observations) {
        this.jdbcClient = jdbcClient;
        this.observations = observations;
    }

    @Override
    public Wallet insert(UUID userId) {
        return jdbcClient
                .sql("""
                        INSERT INTO ledger.wallets (user_id)
                        VALUES (:userId)
                        RETURNING id, user_id, balance, currency, status, created_at, updated_at
                        """)
                .param("userId", userId)
                .query(this::mapWallet)
                .single();
    }

    @Override
    public Optional<Wallet> findByUserId(UUID userId) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, balance, currency, status, created_at, updated_at
                        FROM ledger.wallets
                        WHERE user_id = :userId
                        """)
                .param("userId", userId)
                .query(this::mapWallet)
                .optional();
    }

    @Override
    public Optional<Wallet> findByUserIdForUpdate(UUID userId) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, balance, currency, status, created_at, updated_at
                        FROM ledger.wallets
                        WHERE user_id = :userId
                        FOR NO KEY UPDATE
                        """)
                .param("userId", userId)
                .query(this::mapWallet)
                .optional();
    }

    @Override
    public List<Wallet> findByIdsInOrderForUpdate(UUID firstWalletId, UUID secondWalletId) {
        return Observation.createNotStarted("wallet.db.lock", observations)
                .observe(() -> lockWallets(firstWalletId, secondWalletId));
    }

    /**
     * NO KEY: other transactions that change the wallet wait, but not those that insert a row which only refers to it
     * (a risk alert, a daily summary). Those need to know just that the id stays, and it never changes.
     */
    private List<Wallet> lockWallets(UUID firstWalletId, UUID secondWalletId) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, balance, currency, status, created_at, updated_at
                        FROM ledger.wallets
                        WHERE id IN (:firstId, :secondId)
                        ORDER BY id ASC
                        FOR NO KEY UPDATE
                        """)
                .param("firstId", firstWalletId)
                .param("secondId", secondWalletId)
                .query(this::mapWallet)
                .list();
    }

    @Override
    public Wallet updateBalance(UUID walletId, BigDecimal newBalance) {
        return Observation.createNotStarted("wallet.db.balance", observations)
                .observe(() -> writeBalance(walletId, newBalance));
    }

    private Wallet writeBalance(UUID walletId, BigDecimal newBalance) {
        return jdbcClient
                .sql("""
                        UPDATE ledger.wallets
                        SET balance = :balance, updated_at = NOW()
                        WHERE id = :id
                        RETURNING id, user_id, balance, currency, status, created_at, updated_at
                        """)
                .param("balance", newBalance)
                .param("id", walletId)
                .query(this::mapWallet)
                .single();
    }

    @Override
    public Optional<Wallet> findByIdForUpdate(UUID walletId) {
        return jdbcClient.sql("""
                        SELECT id, user_id, balance, currency, status, created_at, updated_at
                        FROM ledger.wallets
                        WHERE id = :id
                        FOR NO KEY UPDATE
                        """).param("id", walletId).query(this::mapWallet).optional();
    }

    @Override
    public Wallet updateStatus(UUID walletId, String status) {
        return jdbcClient
                .sql("""
                        UPDATE ledger.wallets
                        SET status = :status, updated_at = NOW()
                        WHERE id = :id
                        RETURNING id, user_id, balance, currency, status, created_at, updated_at
                        """)
                .param("status", status)
                .param("id", walletId)
                .query(this::mapWallet)
                .single();
    }

    @Override
    public Optional<Wallet> findById(UUID walletId) {
        return jdbcClient.sql("""
                        SELECT id, user_id, balance, currency, status, created_at, updated_at
                        FROM ledger.wallets
                        WHERE id = :id
                        """).param("id", walletId).query(this::mapWallet).optional();
    }

    @Override
    public List<UUID> findIdsAfter(UUID afterId, int limit) {
        return jdbcClient
                .sql("""
                        SELECT id
                        FROM ledger.wallets
                        WHERE (:afterId::uuid IS NULL OR id > :afterId::uuid)
                        ORDER BY id
                        LIMIT :limit
                        """)
                .param("afterId", afterId, java.sql.Types.OTHER)
                .param("limit", limit)
                .query(UUID.class)
                .list();
    }

    @Override
    public Optional<BigDecimal> findDailyTransferLimit(UUID walletId) {
        return jdbcClient
                .sql("SELECT daily_transfer_limit FROM ledger.wallets WHERE id = :id"
                        + " AND daily_transfer_limit IS NOT NULL")
                .param("id", walletId)
                .query(BigDecimal.class)
                .optional();
    }

    @Override
    public void updateDailyTransferLimit(UUID walletId, BigDecimal dailyLimit) {
        jdbcClient
                .sql("UPDATE ledger.wallets SET daily_transfer_limit = :limit, updated_at = NOW() WHERE id = :id")
                .param("id", walletId)
                .param("limit", dailyLimit, java.sql.Types.NUMERIC)
                .update();
    }

    private Wallet mapWallet(ResultSet rs, int rowNum) throws SQLException {
        return new Wallet(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getBigDecimal("balance"),
                rs.getString("currency").trim(),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
