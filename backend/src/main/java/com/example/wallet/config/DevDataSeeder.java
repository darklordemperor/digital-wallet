package com.example.wallet.config;

import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
@ConditionalOnProperty(name = "wallet.seed.enabled", havingValue = "true")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);
    private static final long SEED_LOCK = 7_241_903_356L;
    private static final String DEMO_EMAIL_MARKER = "alice@wallet.demo";
    private static final String DEMO_PASSWORD = "DemoPass123!";
    private static final int TOPUPS_PER_USER = 5;
    private static final List<String> SAMPLE_NOTES = List.of(
            "Morning coffee",
            "Team lunch split",
            "Concert ticket",
            "Internet bill",
            "Weekend trip",
            "Grocery run",
            "Gym membership",
            "Book club",
            "Taxi fare",
            "Dinner with friends",
            "Monthly subscription",
            "Birthday gift");

    private final JdbcClient jdbcClient;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final int transferCount;
    private final PersonalDataCipher cipher;

    public DevDataSeeder(
            JdbcClient jdbcClient,
            PasswordEncoder passwordEncoder,
            Clock clock,
            PersonalDataCipher cipher,
            @Value("${wallet.seed.transfer-count:450}") int transferCount) {
        this.jdbcClient = jdbcClient;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.cipher = cipher;
        this.transferCount = transferCount;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Instances that start together: the second one waits, and then finds the data.
        jdbcClient.sql("SET LOCAL lock_timeout = '60s'").update();
        jdbcClient
                .sql("SELECT pg_advisory_xact_lock(:key)")
                .param("key", SEED_LOCK)
                .query()
                .singleRow();
        Integer existing = jdbcClient
                .sql("SELECT COUNT(*) FROM identity.users WHERE email = :email")
                .param("email", DEMO_EMAIL_MARKER)
                .query(Integer.class)
                .single();
        if (existing != null && existing > 0) {
            log.info("Dev mock data already seeded (found {}), skipping.", DEMO_EMAIL_MARKER);
            // Added after the first seed run: databases seeded earlier get the aliases now.
            seedPaymentAliases();
            return;
        }

        long startMs = System.currentTimeMillis();
        // A fixed seed gives every developer the same demo data; nothing secret comes from it.
        @SuppressWarnings("java:S2245")
        Random random = new Random(20261217L);
        Instant now = Instant.now(clock);
        String passwordHash = passwordEncoder.encode(DEMO_PASSWORD);

        List<SeedAccount> accounts = createDemoAccounts(passwordHash, now.minus(30, ChronoUnit.DAYS));
        // Admin is a monitoring-only operator and never receives seeded retail top-ups or transfers.
        List<SeedAccount> customerAccounts = accounts.stream()
                .filter(a -> !"admin@wallet.demo".equals(a.email()))
                .toList();
        Map<UUID, BigDecimal> balances = new HashMap<>();
        for (SeedAccount account : accounts) {
            balances.put(account.walletId(), BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY));
        }

        int topupTotal = seedTopups(customerAccounts, balances, random, now);
        int transferTotal = seedTransfers(customerAccounts, balances, random, now);

        for (SeedAccount account : accounts) {
            jdbcClient
                    .sql("UPDATE ledger.wallets SET balance = :balance, updated_at = :updatedAt WHERE id = :id")
                    .param("balance", balances.get(account.walletId()))
                    .param("updatedAt", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                    .param("id", account.walletId())
                    .update();
        }

        seedPaymentAliases();

        long elapsedMs = System.currentTimeMillis() - startMs;
        log.info(
                "Seeded dev mock data in {} ms: {} users, {} topups, {} transfers ({} ledger entries).",
                elapsedMs,
                accounts.size(),
                topupTotal,
                transferTotal,
                topupTotal + (transferTotal * 2));
    }

    /**
     * Mock PromptPay phones and bank accounts for the main demo users, plus saved recipients for Alice, so paying by
     * account number works right away. Idempotent (ON CONFLICT DO NOTHING).
     */
    private void seedPaymentAliases() {
        String[][] aliases = {
            {"alice@wallet.demo", "PROMPTPAY_PHONE", null, "0811111111"},
            {"alice@wallet.demo", "BANK_ACCOUNT", "004", "1111111111"},
            {"bob@wallet.demo", "PROMPTPAY_PHONE", null, "0822222222"},
            {"bob@wallet.demo", "BANK_ACCOUNT", "014", "2222222222"},
            {"charlie@wallet.demo", "PROMPTPAY_PHONE", null, "0833333333"},
            {"charlie@wallet.demo", "BANK_ACCOUNT", "030", "333333333333"},
            {"user01@wallet.demo", "BANK_ACCOUNT", "006", "4444444444"},
            {"user02@wallet.demo", "BANK_ACCOUNT", "002", "5555555555"},
            {"user03@wallet.demo", "BANK_ACCOUNT", "011", "6666666666"},
            {"user04@wallet.demo", "BANK_ACCOUNT", "025", "7777777777"},
            {"user05@wallet.demo", "BANK_ACCOUNT", "069", "8888888888"},
            {"user06@wallet.demo", "BANK_ACCOUNT", "022", "9999999999"},
            {"user07@wallet.demo", "BANK_ACCOUNT", "067", "1010101010"},
            {"user08@wallet.demo", "BANK_ACCOUNT", "024", "1212121212"},
            {"user09@wallet.demo", "BANK_ACCOUNT", "073", "1313131313"},
            {"user10@wallet.demo", "BANK_ACCOUNT", "033", "141414141414"},
            {"user11@wallet.demo", "BANK_ACCOUNT", "034", "151515151515"}
        };
        int added = 0;
        for (String[] alias : aliases) {
            added += jdbcClient
                    .sql("""
                            INSERT INTO recipient.payment_aliases
                                (wallet_id, alias_type, bank_code, alias_value, alias_value_index)
                            SELECT w.id, :type, :bankCode, :value, :index
                            FROM ledger.wallets w JOIN identity.users u ON u.id = w.user_id
                            WHERE u.email = :email
                            ON CONFLICT ON CONSTRAINT payment_aliases_unique DO NOTHING
                            """)
                    .param("email", alias[0])
                    .param("type", alias[1])
                    .param("bankCode", alias[2], java.sql.Types.CHAR)
                    .param("value", cipher.encrypt(alias[3]))
                    .param("index", cipher.index(alias[3]))
                    .update();
        }
        String[][] saved = {
            {"BANK_ACCOUNT", "014", "2222222222", "Bob (SCB)"},
            {"PROMPTPAY_PHONE", null, "0833333333", "Charlie (PromptPay)"}
        };
        for (String[] entry : saved) {
            jdbcClient
                    .sql("""
                            INSERT INTO recipient.saved_recipients
                                (owner_user_id, recipient_type, bank_code, recipient_value, recipient_value_index,
                                 nickname)
                            SELECT u.id, :type, :bankCode, :value, :index, :nickname FROM identity.users u
                                WHERE u.email = :email
                            ON CONFLICT ON CONSTRAINT saved_recipients_unique DO NOTHING
                            """)
                    .param("email", "alice@wallet.demo")
                    .param("type", entry[0])
                    .param("bankCode", entry[1], java.sql.Types.CHAR)
                    .param("value", cipher.encrypt(entry[2]))
                    .param("index", cipher.index(entry[2]))
                    .param("nickname", entry[3])
                    .update();
        }
        if (added > 0) {
            log.info("Seeded {} mock payment aliases (PromptPay phones and bank accounts).", added);
        }
    }

    private List<SeedAccount> createDemoAccounts(String passwordHash, Instant createdAt) {
        List<AccountSpec> specs = new ArrayList<>();
        specs.add(new AccountSpec("alice@wallet.demo", "Alice Somchai", "USER"));
        specs.add(new AccountSpec("bob@wallet.demo", "Bob Nattapong", "USER"));
        specs.add(new AccountSpec("charlie@wallet.demo", "Charlie Preecha", "USER"));
        specs.add(new AccountSpec("admin@wallet.demo", "Wallet Admin", "ADMIN"));
        for (int i = 1; i <= 16; i++) {
            String suffix = String.format("%02d", i);
            specs.add(new AccountSpec("user" + suffix + "@wallet.demo", "Demo Member " + suffix, "USER"));
        }

        OffsetDateTime ts = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
        List<SeedAccount> accounts = new ArrayList<>(specs.size());
        for (AccountSpec spec : specs) {
            UUID userId = jdbcClient
                    .sql("""
                            INSERT INTO identity.users (
                                email, password_hash, full_name, role, email_verified_at, created_at, updated_at)
                            VALUES (:email, :passwordHash, :fullName, :role, :ts, :ts, :ts)
                            RETURNING id
                            """)
                    .param("email", spec.email())
                    .param("passwordHash", passwordHash)
                    .param("fullName", spec.fullName())
                    .param("role", spec.role())
                    .param("ts", ts)
                    .query(UUID.class)
                    .single();

            UUID walletId = jdbcClient
                    .sql("""
                            INSERT INTO ledger.wallets (user_id, created_at, updated_at)
                            VALUES (:userId, :ts, :ts)
                            RETURNING id
                            """)
                    .param("userId", userId)
                    .param("ts", ts)
                    .query(UUID.class)
                    .single();

            accounts.add(new SeedAccount(userId, walletId, spec.email()));
        }
        return accounts;
    }

    private int seedTopups(List<SeedAccount> accounts, Map<UUID, BigDecimal> balances, Random random, Instant now) {
        int count = 0;
        for (SeedAccount account : accounts) {
            for (int i = 0; i < TOPUPS_PER_USER; i++) {
                BigDecimal amount =
                        BigDecimal.valueOf(2000L + (random.nextInt(9) * 1000L)).setScale(2, RoundingMode.UNNECESSARY);
                Instant createdAt = now.minus(29, ChronoUnit.DAYS).plus(i * 4L + random.nextInt(3), ChronoUnit.HOURS);
                OffsetDateTime ts = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);

                String key = "seed-topup-" + account.email() + "-" + i;
                String hash = sha256Hex("TOPUP|" + amount.toPlainString());

                UUID topupId = jdbcClient
                        .sql("""
                                INSERT INTO payment.topups
                                    (wallet_id, idempotency_key, request_hash, amount, created_at)
                                VALUES (:walletId, :key, :hash, :amount, :ts)
                                RETURNING id
                                """)
                        .param("walletId", account.walletId())
                        .param("key", key)
                        .param("hash", hash)
                        .param("amount", amount)
                        .param("ts", ts)
                        .query(UUID.class)
                        .single();

                BigDecimal balanceAfter = balances.get(account.walletId()).add(amount);
                balances.put(account.walletId(), balanceAfter);

                jdbcClient
                        .sql("""
                                INSERT INTO ledger.ledger_entries (
                                    wallet_id, counterparty_wallet_id, entry_type, direction,
                                    amount, balance_after, reference_type, reference_id, created_at
                                )
                                VALUES (:walletId, NULL, 'TOPUP', 'CREDIT', :amount, :balanceAfter,
                                        'TOPUP', :refId, :ts)
                                """)
                        .param("walletId", account.walletId())
                        .param("amount", amount)
                        .param("balanceAfter", balanceAfter)
                        .param("refId", topupId)
                        .param("ts", ts)
                        .update();

                jdbcClient
                        .sql("""
                                INSERT INTO audit.audit_logs (
                                    actor_user_id, action, entity_type, entity_id, request_id, metadata, created_at
                                )
                                VALUES (:userId, 'TOPUP_COMPLETED', 'TOPUP', :entityId, 'seed',
                                        CAST(:metadata AS jsonb), :ts)
                                """)
                        .param("userId", account.userId())
                        .param("entityId", topupId)
                        .param("metadata", "{\"amount\":\"" + amount.toPlainString() + "\"}")
                        .param("ts", ts)
                        .update();
                count++;
            }
        }
        return count;
    }

    private int seedTransfers(List<SeedAccount> accounts, Map<UUID, BigDecimal> balances, Random random, Instant now) {
        long spanSeconds = 28L * 24L * 3600L;
        List<Instant> timestamps = new ArrayList<>(transferCount);
        for (int i = 0; i < transferCount; i++) {
            // Bias 35% of transfers into the last 7 days so the 7-day chart is rich
            long offsetSeconds = (i % 3 == 0) ? random.nextLong(7L * 24L * 3600L) : random.nextLong(spanSeconds);
            timestamps.add(now.minusSeconds(offsetSeconds + 60));
        }
        timestamps.sort(Comparator.naturalOrder());

        int count = 0;
        for (int i = 0; i < timestamps.size(); i++) {
            SeedAccount sender = pickAccount(accounts, random, i % 5 == 0 ? 0 : (i % 5 == 1 ? 1 : -1));
            SeedAccount recipient = pickAccount(accounts, random, i % 5 == 2 ? 0 : (i % 5 == 3 ? 1 : -1));
            if (sender.walletId().equals(recipient.walletId())) {
                recipient = accounts.get((accounts.indexOf(sender) + 1) % accounts.size());
            }

            BigDecimal senderBalance = balances.get(sender.walletId());
            BigDecimal amount =
                    BigDecimal.valueOf(50L + (random.nextInt(40) * 25L)).setScale(2, RoundingMode.UNNECESSARY);
            if (senderBalance.compareTo(amount) < 0) {
                continue;
            }

            String note = SAMPLE_NOTES.get(random.nextInt(SAMPLE_NOTES.size()));
            Instant createdAt = timestamps.get(i);
            OffsetDateTime ts = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
            String key = "seed-tx-" + i;
            String hash = sha256Hex("TRANSFER|" + recipient.email() + "|" + amount.toPlainString() + "|" + note);

            UUID transferId = jdbcClient
                    .sql("""
                            INSERT INTO transfer.transfers (
                                from_wallet_id, to_wallet_id, idempotency_key, request_hash, amount, note, created_at
                            )
                            VALUES (:fromId, :toId, :key, :hash, :amount, :note, :ts)
                            RETURNING id
                            """)
                    .param("fromId", sender.walletId())
                    .param("toId", recipient.walletId())
                    .param("key", key)
                    .param("hash", hash)
                    .param("amount", amount)
                    .param("note", note)
                    .param("ts", ts)
                    .query(UUID.class)
                    .single();

            BigDecimal senderAfter = senderBalance.subtract(amount);
            BigDecimal recipientAfter = balances.get(recipient.walletId()).add(amount);
            balances.put(sender.walletId(), senderAfter);
            balances.put(recipient.walletId(), recipientAfter);

            insertTransferLedger(
                    sender.walletId(),
                    recipient.walletId(),
                    "TRANSFER_OUT",
                    "DEBIT",
                    amount,
                    senderAfter,
                    transferId,
                    ts);
            insertTransferLedger(
                    recipient.walletId(),
                    sender.walletId(),
                    "TRANSFER_IN",
                    "CREDIT",
                    amount,
                    recipientAfter,
                    transferId,
                    ts);

            jdbcClient
                    .sql("""
                            INSERT INTO audit.audit_logs (
                                actor_user_id, action, entity_type, entity_id, request_id, metadata, created_at
                            )
                            VALUES (:userId, 'TRANSFER_COMPLETED', 'TRANSFER', :entityId, 'seed',
                                    CAST(:metadata AS jsonb), :ts)
                            """)
                    .param("userId", sender.userId())
                    .param("entityId", transferId)
                    .param("metadata", "{\"amount\":\"" + amount.toPlainString() + "\"}")
                    .param("ts", ts)
                    .update();

            LocalDate summaryDate = createdAt.atOffset(ZoneOffset.UTC).toLocalDate();
            upsertDailySummary(sender.walletId(), summaryDate, BigDecimal.ZERO, amount);
            upsertDailySummary(recipient.walletId(), summaryDate, amount, BigDecimal.ZERO);
            count++;
        }
        return count;
    }

    private SeedAccount pickAccount(List<SeedAccount> accounts, Random random, int preferredIndex) {
        if (preferredIndex >= 0 && preferredIndex < accounts.size()) {
            return accounts.get(preferredIndex);
        }
        return accounts.get(random.nextInt(accounts.size()));
    }

    private void insertTransferLedger(
            UUID walletId,
            UUID counterpartyWalletId,
            String entryType,
            String direction,
            BigDecimal amount,
            BigDecimal balanceAfter,
            UUID transferId,
            OffsetDateTime ts) {
        jdbcClient
                .sql("""
                        INSERT INTO ledger.ledger_entries (
                            wallet_id, counterparty_wallet_id, entry_type, direction,
                            amount, balance_after, reference_type, reference_id, created_at
                        )
                        VALUES (:walletId, :counterpartyId, :entryType, :direction,
                                :amount, :balanceAfter, 'TRANSFER', :refId, :ts)
                        """)
                .param("walletId", walletId)
                .param("counterpartyId", counterpartyWalletId)
                .param("entryType", entryType)
                .param("direction", direction)
                .param("amount", amount)
                .param("balanceAfter", balanceAfter)
                .param("refId", transferId)
                .param("ts", ts)
                .update();
    }

    private void upsertDailySummary(UUID walletId, LocalDate date, BigDecimal totalIn, BigDecimal totalOut) {
        jdbcClient
                .sql("""
                        INSERT INTO reporting.daily_wallet_summaries (
                            wallet_id, summary_date, total_in, total_out, transfer_count
                        )
                        VALUES (:walletId, :summaryDate, :totalIn, :totalOut, 1)
                        ON CONFLICT (wallet_id, summary_date)
                        DO UPDATE SET
                            total_in = daily_wallet_summaries.total_in + EXCLUDED.total_in,
                            total_out = daily_wallet_summaries.total_out + EXCLUDED.total_out,
                            transfer_count = daily_wallet_summaries.transfer_count + 1,
                            updated_at = NOW()
                        """)
                .param("walletId", walletId)
                .param("summaryDate", date)
                .param("totalIn", totalIn)
                .param("totalOut", totalOut)
                .update();
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    private record AccountSpec(String email, String fullName, String role) {}

    private record SeedAccount(UUID userId, UUID walletId, String email) {}
}
