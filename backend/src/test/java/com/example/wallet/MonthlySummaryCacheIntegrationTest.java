package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.reporting.application.usecase.MonthlySummaryCache;
import com.example.wallet.reporting.application.usecase.MonthlySummaryUseCase;
import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.model.BangkokMonth;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/** Spring Cache on Redis for closed-month summaries: hit/miss, TTL, refresh, evict, isolation, Redis down. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"wallet.cache.store=redis", "wallet.cache.ttl=PT10M"})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MonthlySummaryCacheIntegrationTest {

    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379);

    static {
        REDIS.start();
    }

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    private MonthlySummaryUseCase useCase;

    @Autowired
    private MonthlySummaryCache cache;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private Clock clock;

    @Test
    @Order(1)
    void closedMonthShouldBeCachedPerWalletRefreshedAndEvicted() {
        BangkokMonth previous = BangkokMonth.previous(clock);
        YearMonth month = previous.month();
        User alice = newUser("cache-alice");
        Wallet aliceWallet = walletRepository.findByUserId(alice.id()).orElseThrow();
        topupInMonth(alice, "100.00", previous);

        MonthlySummary first = useCase.get(alice.id(), month);
        assertThat(first.totalIn()).isEqualByComparingTo("100.00");
        assertThat(first.topups()).isEqualByComparingTo("100.00");
        String key = "wallet:cache:monthlySummary::" + aliceWallet.id() + ":" + month;
        assertThat(redis.hasKey(key)).isTrue();
        assertThat(redis.getExpire(key)).isBetween(1L, 600L);

        // A row added behind the cache's back is not seen until a refresh: proof the second read was a hit.
        topupInMonth(alice, "50.00", previous);
        assertThat(useCase.get(alice.id(), month).totalIn()).isEqualByComparingTo("100.00");
        assertThat(useCase.refresh(alice.id(), month).totalIn()).isEqualByComparingTo("150.00");
        assertThat(useCase.get(alice.id(), month).totalIn()).isEqualByComparingTo("150.00");

        // Another user asking for the same month only ever gets their own wallet's entry.
        User bob = newUser("cache-bob");
        MonthlySummary bobs = useCase.get(bob.id(), month);
        assertThat(bobs.walletId()).isNotEqualTo(aliceWallet.id());
        assertThat(bobs.totalIn()).isEqualByComparingTo("0");

        cache.evictAll();
        assertThat(redis.hasKey(key)).isFalse();

        assertThatThrownBy(() -> useCase.get(alice.id(), YearMonth.now(clock.withZone(BangkokMonth.ZONE))))
                .isInstanceOf(InvalidInputException.class);
    }

    /** Entries hold the Java class name, so ones written before {@link MonthlySummary} moved are unreadable. */
    @Test
    @Order(2)
    void entryWrittenBeforeTheClassMovedShouldBeRecomputedAndReplaced() throws IOException {
        BangkokMonth previous = BangkokMonth.previous(clock);
        User dave = newUser("cache-dave");
        UUID walletId = walletRepository.findByUserId(dave.id()).orElseThrow().id();
        topupInMonth(dave, "70.00", previous);
        MonthlySummary current = useCase.get(dave.id(), previous.month());
        byte[] key =
                ("wallet:cache:monthlySummary::" + walletId + ":" + previous.month()).getBytes(StandardCharsets.UTF_8);
        byte[] oldEntry = serializedAs(current, "com.example.wallet.domain.model.MonthlySummary");
        redis.execute((RedisCallback<Boolean>)
                connection -> connection.stringCommands().set(key, oldEntry));
        double errorsBefore = meterRegistry.get("wallet.cache.errors").counter().count();

        assertThat(useCase.get(dave.id(), previous.month()).totalIn()).isEqualByComparingTo("70.00");
        double errorsAfterFirstRead =
                meterRegistry.get("wallet.cache.errors").counter().count();
        assertThat(errorsAfterFirstRead).isGreaterThan(errorsBefore);

        // The first read replaced the entry, so the next one is a normal hit.
        assertThat(useCase.get(dave.id(), previous.month()).totalIn()).isEqualByComparingTo("70.00");
        assertThat(meterRegistry.get("wallet.cache.errors").counter().count()).isEqualTo(errorsAfterFirstRead);
    }

    @Test
    @Order(3)
    void redisOutageShouldFallBackToTheDatabase() {
        BangkokMonth previous = BangkokMonth.previous(clock);
        User carol = newUser("cache-carol");
        topupInMonth(carol, "42.00", previous);
        double errorsBefore = meterRegistry.get("wallet.cache.errors").counter().count();

        REDIS.stop();

        assertThat(useCase.get(carol.id(), previous.month()).totalIn()).isEqualByComparingTo("42.00");
        assertThat(meterRegistry.get("wallet.cache.errors").counter().count()).isGreaterThan(errorsBefore);
    }

    /** Java-serialized {@code value} with its class name replaced, as an older version of the app wrote it. */
    private static byte[] serializedAs(Object value, String className) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ObjectOutputStream objects = new ObjectOutputStream(out)) {
            objects.writeObject(value);
        }
        String stream = out.toString(StandardCharsets.ISO_8859_1);
        String current = lengthPrefixed(value.getClass().getName());
        assertThat(stream).contains(current);
        return stream.replace(current, lengthPrefixed(className)).getBytes(StandardCharsets.ISO_8859_1);
    }

    private static String lengthPrefixed(String name) {
        return "" + (char) (name.length() >> 8) + (char) (name.length() & 0xFF) + name;
    }

    private void topupInMonth(User user, String amount, BangkokMonth month) {
        var result = topupUseCase.execute(user.id(), "cache-" + UUID.randomUUID(), new BigDecimal(amount), "req");
        // Move this top-up's ledger entry into the closed month (middle of the month, Bangkok time).
        jdbcClient
                .sql("UPDATE ledger.ledger_entries SET created_at = :at WHERE reference_type = 'TOPUP'"
                        + " AND reference_id = :id")
                .param("at", OffsetDateTime.ofInstant(month.start().plusSeconds(86_400 * 10), ZoneOffset.UTC))
                .param("id", result.topupId())
                .update();
    }

    private User newUser(String prefix) {
        User user = userRepository.insert(prefix + "-" + UUID.randomUUID() + "@example.com", "hash", "Cache");
        walletRepository.insert(user.id());
        return user;
    }
}
