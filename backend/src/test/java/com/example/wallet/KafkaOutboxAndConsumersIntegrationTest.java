package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.shared.adapter.out.messaging.OutboxEventPublisher;
import com.example.wallet.shared.config.KafkaConfig;
import com.example.wallet.transfer.api.TransferResult;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class KafkaOutboxAndConsumersIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private TransferUseCase transferUseCase;

    @Autowired
    private OutboxEventPublisher outboxEventPublisher;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ConsumerFactory<String, String> consumerFactory;

    @Test
    void outboxPublisherAndSummaryConsumerShouldUpdateDailySummariesAndDeduplicateReplays() throws Exception {
        RegisteredUser alice = registerUser("kafka-alice");
        RegisteredUser bob = registerUser("kafka-bob");
        topupUseCase.execute(alice.userId(), "seed-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req-seed");

        TransferResult transfer = transferUseCase.execute(
                alice.userId(),
                "kafka-tx-" + UUID.randomUUID(),
                bob.email(),
                new BigDecimal("320.00"),
                "Kafka summary test",
                "req-kafka");

        outboxEventPublisher.publishPendingEvents();

        // Wait until outbox row is marked published
        waitUntil(
                () -> jdbcClient
                                .sql("SELECT COUNT(*) FROM shared.outbox_events "
                                        + "WHERE aggregate_id = :id AND published_at IS NOT NULL")
                                .param("id", transfer.transferId())
                                .query(Integer.class)
                                .single()
                        == 1,
                10_000);

        // Wait until DailySummaryConsumer populates daily_wallet_summaries for Alice and Bob
        waitUntil(
                () -> jdbcClient
                                .sql("SELECT COUNT(*) FROM reporting.daily_wallet_summaries "
                                        + "WHERE wallet_id = :id AND total_out = 320.00")
                                .param("id", alice.walletId())
                                .query(Integer.class)
                                .single()
                        == 1,
                15_000);

        BigDecimal bobTotalIn = jdbcClient
                .sql("SELECT COALESCE(SUM(total_in), 0) FROM reporting.daily_wallet_summaries WHERE wallet_id = :id")
                .param("id", bob.walletId())
                .query(BigDecimal.class)
                .single();
        assertThat(bobTotalIn).isEqualByComparingTo("320.00");

        // Verify GET /api/v1/summaries/daily returns 7 days including today's 320.00 out
        mockMvc.perform(get("/api/v1/summaries/daily")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .param("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(7))
                .andExpect(jsonPath("$.items.length()").value(7))
                .andExpect(jsonPath("$.items[6].totalOut").value(320.00));

        // Replay exact same event with same X-Event-Id -> must be deduplicated
        UUID eventId = jdbcClient
                .sql("SELECT id FROM shared.outbox_events WHERE aggregate_id = :id")
                .param("id", transfer.transferId())
                .query(UUID.class)
                .single();
        String payload = jdbcClient
                .sql("SELECT payload::text FROM shared.outbox_events WHERE id = :id")
                .param("id", eventId)
                .query(String.class)
                .single();

        ProducerRecord<String, String> duplicateRecord = new ProducerRecord<>(
                KafkaConfig.TRANSFER_COMPLETED_TOPIC, transfer.transferId().toString(), payload);
        duplicateRecord
                .headers()
                .add(OutboxEventPublisher.EVENT_ID_HEADER, eventId.toString().getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(duplicateRecord).get(5, TimeUnit.SECONDS);

        // Wait briefly and verify no double-counting occurred
        Thread.sleep(1500);
        BigDecimal aliceTotalOutAfterReplay = jdbcClient
                .sql("SELECT COALESCE(SUM(total_out), 0) FROM reporting.daily_wallet_summaries WHERE wallet_id = :id")
                .param("id", alice.walletId())
                .query(BigDecimal.class)
                .single();
        assertThat(aliceTotalOutAfterReplay).isEqualByComparingTo("320.00");

        // The notification consumer stored exactly one inbox entry for Bob despite the replay.
        waitUntil(() -> countTransferNotifications(bob.userId(), transfer.transferId()) >= 1, 15_000);
        assertThat(countTransferNotifications(bob.userId(), transfer.transferId()))
                .isEqualTo(1);
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(1));
        mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.accessToken()))
                .andExpect(jsonPath("$[0].title").value("Money received"))
                .andExpect(jsonPath("$[0].body").value(org.hamcrest.Matchers.endsWith("sent you 320.00 THB.")))
                .andExpect(jsonPath("$[0].read").value(false));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                "/api/v1/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.accessToken()))
                .andExpect(jsonPath("$.updated").value(1));
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.accessToken()))
                .andExpect(jsonPath("$.unread").value(0));
    }

    private int countTransferNotifications(UUID userId, UUID transferId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM notification.notifications WHERE user_id = :userId AND reference_id = :ref")
                .param("userId", userId)
                .param("ref", transferId)
                .query(Integer.class)
                .single();
    }

    @Test
    void malformedEventShouldRetryAndLandOnDeadLetterTopic() throws Exception {
        String poisonKey = "poison-" + UUID.randomUUID();
        kafkaTemplate
                .send(KafkaConfig.TRANSFER_COMPLETED_TOPIC, poisonKey, "{invalid-json-payload")
                .get(5, TimeUnit.SECONDS);

        boolean foundOnDlt = false;
        try (Consumer<String, String> dltConsumer =
                consumerFactory.createConsumer("dlt-verifier-" + UUID.randomUUID(), "")) {
            dltConsumer.subscribe(List.of(KafkaConfig.TRANSFER_COMPLETED_DLT));
            long deadline = System.currentTimeMillis() + 20_000;
            while (System.currentTimeMillis() < deadline && !foundOnDlt) {
                ConsumerRecords<String, String> records = dltConsumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> rec : records) {
                    if (poisonKey.equals(rec.key())) {
                        foundOnDlt = true;
                        break;
                    }
                }
            }
        }

        assertThat(foundOnDlt)
                .as("Expected malformed record with key %s to reach DLT", poisonKey)
                .isTrue();
    }

    private void waitUntil(BooleanSupplier condition, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(200);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private RegisteredUser registerUser(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        String body = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "fullName": "%s User"
                }
                """.formatted(email, prefix);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new RegisteredUser(
                UUID.fromString(json.get("user").get("id").asText()),
                email,
                UUID.fromString(json.get("walletId").asText()),
                json.get("accessToken").asText());
    }

    private record RegisteredUser(UUID userId, String email, UUID walletId, String accessToken) {}
}
