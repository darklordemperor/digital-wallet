package com.example.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** From an event on Kafka to what the signed-in user sees, without the wallet running. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTracing
@ExtendWith(OutputCaptureExtension.class)
class NotificationServiceIntegrationTest {

    private static final String TRANSFER_COMPLETED = "wallet.transfer.completed";
    private static final String NOTIFICATION_REQUESTED = "wallet.notification.requested";
    private static final String EMAIL_REQUESTED = "wallet.email.requested";

    @Autowired
    private MockMvc mockMvc;

    @Value("${test.mailpit-url}")
    private String mailpitUrl;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ConsumerFactory<String, String> consumerFactory;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private StringRedisTemplate redis;

    @Value("${notification.message-encryption-key}")
    private String messageKey;

    private static final RSAKey WALLET_KEY = newKey();
    private static final AtomicReference<List<RSAKey>> PUBLISHED = new AtomicReference<>(List.of(WALLET_KEY));
    private static final HttpServer WALLET = startWallet();

    @DynamicPropertySource
    static void wallet(DynamicPropertyRegistry registry) {
        registry.add(
                "notification.jwks-uri",
                () -> "http://localhost:" + WALLET.getAddress().getPort() + "/jwks");
    }

    @AfterAll
    static void stopWallet() {
        WALLET.stop(0);
    }

    @Test
    void transferShouldReachTheInboxAndTheOpenStreamOnceEvenWhenDeliveredTwice() throws Exception {
        UUID user = UUID.randomUUID();
        MvcResult stream = mockMvc.perform(
                        get("/api/v1/notifications/stream").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andReturn();

        UUID eventId = UUID.randomUUID();
        String event = transferCompleted(user, "\"senderName\":\"Alice Sender\",");
        send(TRANSFER_COMPLETED, eventId, event);
        send(TRANSFER_COMPLETED, eventId, event);
        // Same user, so same partition: once this one is there, both copies above were handled.
        send(TRANSFER_COMPLETED, UUID.randomUUID(), transferCompleted(user, ""));

        waitUntil(() -> count("notifications", user) >= 2);
        mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].body").value("Someone sent you 320.00 THB."))
                .andExpect(jsonPath("$[1].title").value("Money received"))
                .andExpect(jsonPath("$[1].body").value("Alice Sender sent you 320.00 THB."))
                .andExpect(jsonPath("$[1].read").value(false));

        String pushed = stream.getResponse().getContentAsString();
        assertThat(pushed.split("event:transfer-received", -1)).hasSize(3);
        assertThat(pushed).contains("Alice Sender sent you 320.00 THB.").doesNotContain("@example.com");
    }

    @Test
    void userShouldReadOnlyTheirOwnInbox() throws Exception {
        UUID user = UUID.randomUUID();
        UUID reference = UUID.randomUUID();
        // Two requests for the same thing: the inbox keeps one.
        send(NOTIFICATION_REQUESTED, UUID.randomUUID(), notificationRequested(user, reference));
        send(NOTIFICATION_REQUESTED, UUID.randomUUID(), notificationRequested(user, reference));
        send(NOTIFICATION_REQUESTED, UUID.randomUUID(), notificationRequested(user, UUID.randomUUID()));
        waitUntil(() -> count("notifications", user) >= 2);
        assertThat(count("notifications", user)).isEqualTo(2);

        UUID id = jdbcClient
                .sql("SELECT id FROM notification.notifications WHERE user_id = :user AND reference_id = :reference")
                .param("user", user)
                .param("reference", reference)
                .query(UUID.class)
                .single();
        String read = "/api/v1/notifications/" + id + "/read";
        mockMvc.perform(post(read).header(HttpHeaders.AUTHORIZATION, bearer(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
        mockMvc.perform(post(read).header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isNoContent());
        expectUnread(user, 1);
        mockMvc.perform(post("/api/v1/notifications/read-all").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(jsonPath("$.updated").value(1));
        expectUnread(user, 0);
    }

    @Test
    void emailShouldArriveInTheMailboxOfItsUserOnly() throws Exception {
        UUID user = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        send(EMAIL_REQUESTED, eventId, emailRequested(user, "Your code (ref ABCD)"));
        send(EMAIL_REQUESTED, eventId, emailRequested(user, "Your code (ref ABCD)"));
        send(EMAIL_REQUESTED, UUID.randomUUID(), emailRequested(user, "Your code (ref LAST)"));
        waitUntil(() -> count("mock_emails", user) >= 2);

        mockMvc.perform(get("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].subject").value("Your code (ref LAST)"))
                .andExpect(jsonPath("$[1].to").value("user@example.com"))
                .andExpect(jsonPath("$[1].body").value("Line 1\nLine 2"));
        mockMvc.perform(get("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, bearer(UUID.randomUUID())))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void emailForOutsideShouldLeaveOnceAndNeverShowInTheMailbox() throws Exception {
        UUID user = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        String subject = "Set a new password " + user;
        String event = emailRequested(user, subject, true);
        send(EMAIL_REQUESTED, eventId, event);
        send(EMAIL_REQUESTED, eventId, event);
        // On the same partition, so the two before it are done.
        send(EMAIL_REQUESTED, UUID.randomUUID(), emailRequested(user, "After"));
        waitUntil(() -> count("mock_emails", user) == 1);

        HttpResponse<String> sent = HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder(URI.create(mailpitUrl + "/api/v1/messages?limit=200"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertThat(sent.body()).containsOnlyOnce(subject);
    }

    @Test
    void handlingAnEventShouldContinueTheTraceOfTheRequestBehindIt(CapturedOutput output) throws Exception {
        UUID user = UUID.randomUUID();
        String traceId = UUID.randomUUID().toString().replace("-", "");
        ProducerRecord<String, String> record =
                new ProducerRecord<>(EMAIL_REQUESTED, "key", emailRequested(user, "Traced"));
        record.headers().add("X-Event-Id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
        record.headers()
                .add("traceparent", ("00-" + traceId + "-00f067aa0ba902b7-01").getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
        waitUntil(() -> count("mock_emails", user) == 1);

        assertThat(output.getOut().lines())
                .anyMatch(line -> line.contains(traceId) && line.contains("Mock email stored for user " + user));
    }

    @Test
    void unreadableEventShouldGoToTheDeadLetterTopicAndNotBlockTheNextOne() throws Exception {
        UUID user = UUID.randomUUID();
        String key = "key"; // the same partition as the readable one after it
        kafkaTemplate.send(EMAIL_REQUESTED, key, "{not json").get(5, TimeUnit.SECONDS);
        send(EMAIL_REQUESTED, UUID.randomUUID(), emailRequested(user, "After"));

        waitUntil(() -> count("mock_emails", user) == 1);
        assertThat(deadLetterKeys(EMAIL_REQUESTED + ".DLT", key)).contains(key);
    }

    @Test
    void onlyValidUserTokensOfTheWalletShouldBeAccepted() throws Exception {
        UUID user = UUID.randomUUID();
        Instant future = Instant.now().plusSeconds(60);
        mockMvc.perform(get("/api/v1/mailbox"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        expectStatus(token(user, "USER", future, newKey()), 401);
        expectStatus(token(user, "USER", Instant.now().minusSeconds(120), WALLET_KEY), 401);
        expectStatus(token(user, null, future, WALLET_KEY), 401);
        expectStatus("not-a-token", 401);
        expectStatus(token(user, "ADMIN", future, WALLET_KEY), 403);
        expectStatus(token(user, "USER", future, WALLET_KEY), 200);
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void newKeyOfTheWalletShouldWorkWithoutARestart() throws Exception {
        RSAKey next = newKey();
        PUBLISHED.set(List.of(next, WALLET_KEY));
        String token =
                "Bearer " + token(UUID.randomUUID(), "USER", Instant.now().plusSeconds(60), next);
        // Right after another unknown key it takes up to five seconds.
        waitUntil(() -> mailboxStatus(token) == 200);
        // Tokens signed with the old key still work while the wallet publishes it.
        expectStatus(token(UUID.randomUUID(), "USER", Instant.now().plusSeconds(60), WALLET_KEY), 200);
    }

    @Test
    void badRequestsShouldUseTheErrorFormatOfTheWallet() throws Exception {
        String token = bearer(UUID.randomUUID());
        mockMvc.perform(get("/api/v1/mailbox").param("limit", "many").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(post("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        mockMvc.perform(get("/api/v1/wallets/me").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void eachUserShouldHaveTheirOwnRequestBudget() throws Exception {
        String token = bearer(UUID.randomUUID());
        int allowed = 0;
        MvcResult last;
        do {
            last = mockMvc.perform(get("/api/v1/notifications/stream").header(HttpHeaders.AUTHORIZATION, token))
                    .andReturn();
            allowed++;
        } while (last.getResponse().getStatus() == 200 && allowed < 100);
        // The budget is 30 a minute, plus what is refilled while this test runs.
        assertThat(allowed - 1).isBetween(30, 45);
        assertThat(last.getResponse().getStatus()).isEqualTo(429);
        assertThat(last.getResponse().getContentAsString()).contains("\"code\":\"RATE_LIMITED\"");
        assertThat(last.getResponse().getHeader(HttpHeaders.RETRY_AFTER)).isNotBlank();
        assertThat(redis.keys("notification:ratelimit:notification-stream:*")).isNotEmpty();
        // Other endpoints and other users are not affected.
        mockMvc.perform(get("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/stream")
                        .header(HttpHeaders.AUTHORIZATION, bearer(UUID.randomUUID())))
                .andExpect(status().isOk());
    }

    private int mailboxStatus(String authorization) {
        try {
            return mockMvc.perform(get("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, authorization))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void expectStatus(String token, int expected) throws Exception {
        mockMvc.perform(get("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().is(expected));
    }

    private void expectUnread(UUID user, int expected) throws Exception {
        mockMvc.perform(get("/api/v1/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(jsonPath("$.unread").value(expected));
    }

    /** All records have one key, so they share a partition and are handled in the order they were sent. */
    private void send(String topic, UUID eventId, String payload) throws Exception {
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, "key", payload);
        record.headers().add("X-Event-Id", eventId.toString().getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
    }

    private static String transferCompleted(UUID toUserId, String senderName) {
        return """
                {"transferId":"%s","toUserId":"%s",%s"senderEmail":"a@example.com","amount":"320.00","currency":"THB"}
                """.formatted(UUID.randomUUID(), toUserId, senderName);
    }

    /** Encrypts as the wallet does. */
    private String emailRequested(UUID userId, String subject) throws Exception {
        return emailRequested(userId, subject, false);
    }

    private String emailRequested(UUID userId, String subject, boolean outside) throws Exception {
        String email = """
                {"toEmail":"user@example.com","subject":"%s","body":"Line 1\\nLine 2"%s}
                """.formatted(subject, outside ? ",\"outside\":true" : "");
        byte[] nonce = new byte[12];
        new SecureRandom().nextBytes(nonce);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.ENCRYPT_MODE,
                new SecretKeySpec(Base64.getDecoder().decode(messageKey), "AES"),
                new GCMParameterSpec(128, nonce));
        cipher.updateAAD(userId.toString().getBytes(StandardCharsets.UTF_8));
        byte[] sealed = cipher.doFinal(email.getBytes(StandardCharsets.UTF_8));
        byte[] all = ByteBuffer.allocate(nonce.length + sealed.length)
                .put(nonce)
                .put(sealed)
                .array();
        return "{\"userId\":\"" + userId + "\",\"content\":\"v1:"
                + Base64.getEncoder().encodeToString(all) + "\"}";
    }

    private static String notificationRequested(UUID userId, UUID reference) {
        return """
                {"userId":"%s","type":"TRANSFER_REVERSED","title":"Transfer reversed","body":"Back","referenceId":"%s"}
                """.formatted(userId, reference);
    }

    private List<String> deadLetterKeys(String topic, String wanted) {
        List<String> keys = new java.util.ArrayList<>();
        try (Consumer<String, String> consumer = consumerFactory.createConsumer("dlt-" + UUID.randomUUID(), "")) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (!keys.contains(wanted) && System.nanoTime() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(300))) {
                    keys.add(record.key());
                }
            }
        }
        return keys;
    }

    private long count(String table, UUID user) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM notification." + table + " WHERE user_id = :user")
                .param("user", user)
                .query(Long.class)
                .single();
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private String bearer(UUID user) {
        return "Bearer " + token(user, "USER", Instant.now().plusSeconds(60), WALLET_KEY);
    }

    private static String token(UUID user, String role, Instant expiresAt, RSAKey key) {
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256)
                            .keyID(key.getKeyID())
                            .build(),
                    new JWTClaimsSet.Builder()
                            .subject(user.toString())
                            .claim("email", "user@example.com")
                            .claim("role", role)
                            .expirationTime(Date.from(expiresAt))
                            .build());
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyIDFromThumbprint(true).generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** The one address of the wallet this service calls. */
    private static HttpServer startWallet() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/jwks", exchange -> {
                byte[] body =
                        new JWKSet(List.copyOf(PUBLISHED.get())).toString(true).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
