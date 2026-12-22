package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.toxiproxy.ToxiproxyContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Chaos tests: the app talks to Postgres and Redis through Toxiproxy, so the tests can cut, slow down or
 * black-hole those connections and check the user-visible behaviour (fast 503 + Retry-After, safe retry,
 * degraded rate limiting) and recovery. Own containers and Spring context; Kafka is reached directly.
 */
@Import(ChaosIntegrationTest.KafkaOnly.class)
@SpringBootTest(
        properties = {
            "wallet.rate-limit.enabled=true",
            "wallet.rate-limit.store=redis",
            "wallet.rate-limit.auth-per-minute=1000",
            "wallet.rate-limit.topup-per-minute=1000",
            "wallet.rate-limit.redis.failure-threshold=3",
            "wallet.rate-limit.redis.open-duration=PT2S",
            "spring.datasource.hikari.data-source-properties.socketTimeout=3",
            "spring.datasource.hikari.connection-timeout=2000"
        })
@AutoConfigureMockMvc
class ChaosIntegrationTest {

    private static final Network NETWORK = Network.newNetwork();

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
                    DockerImageName.parse("postgres:18-alpine"))
            .withNetwork(NETWORK)
            .withNetworkAliases("postgres");

    private static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
            .withNetwork(NETWORK)
            .withNetworkAliases("redis");

    private static final ToxiproxyContainer TOXIPROXY =
            new ToxiproxyContainer(DockerImageName.parse("ghcr.io/shopify/toxiproxy:2.12.0")).withNetwork(NETWORK);

    private static Proxy postgresProxy;
    private static Proxy redisProxy;

    static {
        POSTGRES.start();
        REDIS.start();
        TOXIPROXY.start();
        try {
            ToxiproxyClient client = new ToxiproxyClient(TOXIPROXY.getHost(), TOXIPROXY.getControlPort());
            postgresProxy = client.createProxy("postgres", "0.0.0.0:8666", "postgres:5432");
            redisProxy = client.createProxy("redis", "0.0.0.0:8667", "redis:6379");
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class KafkaOnly {
        @Bean
        @ServiceConnection
        KafkaContainer kafkaContainer() {
            return new KafkaContainer(DockerImageName.parse("apache/kafka-native:latest"));
        }
    }

    @DynamicPropertySource
    static void proxiedConnections(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:postgresql://" + TOXIPROXY.getHost() + ":" + TOXIPROXY.getMappedPort(8666) + "/"
                        + POSTGRES.getDatabaseName());
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.data.redis.host", TOXIPROXY::getHost);
        registry.add("spring.data.redis.port", () -> TOXIPROXY.getMappedPort(8667));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MeterRegistry meterRegistry;

    @BeforeAll
    static void allConnectionsHealthy() throws IOException {
        postgresProxy.enable();
        redisProxy.enable();
    }

    @AfterEach
    void heal() throws Exception {
        postgresProxy.enable();
        redisProxy.enable();
        for (var toxic : postgresProxy.toxics().getAll()) {
            toxic.remove();
        }
        for (var toxic : redisProxy.toxics().getAll()) {
            toxic.remove();
        }
        awaitReady();
    }

    @Test
    void databaseOutageShouldFailFastWith503AndARetryWithTheSameKeyShouldCreditOnce() throws Exception {
        String token = register("chaos-outage");
        String key = "chaos-" + UUID.randomUUID();

        postgresProxy.disable();
        long started = System.nanoTime();
        MockHttpServletResponse failed = topup(token, key, "75.00");
        long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(failed.getStatus()).isEqualTo(503);
        assertThat(failed.getHeader("Retry-After")).isNotBlank();
        assertThat(json(failed).get("code").asText()).isEqualTo("SERVICE_UNAVAILABLE");
        assertThat(elapsedMs).as("fails fast instead of hanging").isLessThan(10_000);

        postgresProxy.enable();
        awaitReady();

        MockHttpServletResponse first = topup(token, key, "75.00");
        MockHttpServletResponse replay = topup(token, key, "75.00");
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(replay.getStatus()).as("idempotent replay").isIn(200, 201);
        assertThat(json(replay).get("topupId").asText())
                .isEqualTo(json(first).get("topupId").asText());
        assertThat(balance(token)).isEqualByComparingTo("75.00");
    }

    @Test
    void blackHoledDatabaseShouldBeCutBySocketTimeoutInsteadOfHangingTheRequest() throws Exception {
        String token = register("chaos-blackhole");
        awaitReady();

        // Data stops flowing but the TCP connection stays open (no RST): only a client timeout can end it.
        postgresProxy.toxics().timeout("blackhole", ToxicDirection.UPSTREAM, 0);
        long started = System.nanoTime();
        MockHttpServletResponse response = topup(token, "chaos-" + UUID.randomUUID(), "10.00");
        long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(elapsedMs).as("socketTimeout=3s, not forever").isLessThan(15_000);
    }

    @Test
    void slowRedisShouldOpenTheCircuitAndKeepServingWithTheInMemoryLimiter() throws Exception {
        // Slower than the 500 ms command timeout: every Redis call fails until the circuit opens.
        redisProxy.toxics().latency("slow", ToxicDirection.DOWNSTREAM, 1_500);

        for (int i = 0; i < 5; i++) {
            long started = System.nanoTime();
            MockHttpServletResponse login = login("nobody-" + UUID.randomUUID() + "@example.com");
            long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();
            assertThat(login.getStatus())
                    .as("limiter degrades, auth still answers")
                    .isEqualTo(401);
            if (i >= 3) {
                assertThat(elapsedMs).as("open circuit skips Redis").isLessThan(400);
            }
        }
        assertThat(circuitState()).as("OPEN").isEqualTo(1.0);

        redisProxy.toxics().get("slow").remove();
        Thread.sleep(2_200);
        assertThat(login("nobody-" + UUID.randomUUID() + "@example.com").getStatus())
                .isEqualTo(401);
        assertThat(circuitState())
                .as("CLOSED after a successful half-open probe")
                .isEqualTo(0.0);
    }

    private double circuitState() {
        return meterRegistry.get("wallet.ratelimit.circuit.state").gauge().value();
    }

    private void awaitReady() throws Exception {
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            int status = mockMvc.perform(get("/actuator/health/readiness"))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            if (status == 200) {
                return;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("database did not recover within 30 s");
    }

    private String register(String prefix) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s-%s@example.com", "password": "StrongPassword123!", "fullName": "Chaos"}
                                """.formatted(prefix, UUID.randomUUID())))
                .andReturn()
                .getResponse();
        assertThat(response.getStatus()).isEqualTo(201);
        return json(response).get("accessToken").asText();
    }

    private MockHttpServletResponse topup(String token, String key, String amount) throws Exception {
        return mockMvc.perform(post("/api/v1/topups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": " + amount + "}"))
                .andReturn()
                .getResponse();
    }

    private MockHttpServletResponse login(String email) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "WrongPassword123!"}
                                """.formatted(email)))
                .andReturn()
                .getResponse();
    }

    private java.math.BigDecimal balance(String token) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(
                        get("/api/v1/wallets/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andReturn()
                .getResponse();
        return json(response).get("balance").decimalValue();
    }

    private JsonNode json(MockHttpServletResponse response) throws Exception {
        return objectMapper.readTree(response.getContentAsString());
    }
}
