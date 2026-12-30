package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.domain.model.WebhookSignature;
import com.example.wallet.risk.adapter.in.kafka.RiskAlertConsumer;
import com.example.wallet.shared.adapter.out.messaging.OutboxEventPublisher;
import com.example.wallet.shared.config.KafkaConfig;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RiskWebhookAndStatementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private RiskAlertConsumer riskAlertConsumer;

    @Value("${wallet.payment-gateway.webhook-secret}")
    private String webhookSecret;

    @Test
    void highAmountTransferCreatesRiskAlertAndAdminCanFreezeFromAlert() throws Exception {
        String senderEmail = "risk-sender-" + UUID.randomUUID() + "@example.com";
        String recipientEmail = "risk-rcpt-" + UUID.randomUUID() + "@example.com";
        String adminEmail = "risk-admin-" + UUID.randomUUID() + "@example.com";

        String senderToken = register(senderEmail);
        register(recipientEmail);
        String adminToken = registerAdmin(adminEmail);

        // Top up 45,000 THB and transfer 41,000 THB (>= 80% of 50,000 default daily limit -> HIGH_AMOUNT_RATIO)
        mockMvc.perform(post("/api/v1/topups")
                        .header("Authorization", "Bearer " + senderToken)
                        .header("Idempotency-Key", "risk-topup-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":45000.00}"))
                .andExpect(status().isCreated());

        String transferRes = mockMvc.perform(post("/api/v1/transfers")
                        .header("Authorization", "Bearer " + senderToken)
                        .header("Idempotency-Key", "risk-tx-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"" + recipientEmail + "\",\"amount\":41000.00}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String transferId = objectMapper.readTree(transferRes).get("transferId").asString();

        // Risk rules run in RiskAlertConsumer after the outbox event reaches Kafka, so the alert appears shortly
        // after the transfer commits (never inside its transaction).
        String alertId = awaitOpenAlertForTransfer(adminToken, transferId);
        mockMvc.perform(get("/api/v1/admin/risk-alerts?status=OPEN&size=100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == \"" + alertId + "\")].ruleCode")
                        .value("HIGH_AMOUNT_RATIO"))
                .andExpect(jsonPath("$.items[?(@.id == \"" + alertId + "\")].severity")
                        .value("HIGH"));

        // Redelivery of the same outbox event (at-least-once Kafka) must not add a second alert.
        UUID transferUuid = UUID.fromString(transferId);
        var outbox = jdbcClient
                .sql("SELECT id, payload::text AS payload FROM shared.outbox_events WHERE aggregate_id = :id")
                .param("id", transferUuid)
                .query((rs, n) -> new String[] {rs.getString("id"), rs.getString("payload")})
                .single();
        ConsumerRecord<String, String> redelivery =
                new ConsumerRecord<>(KafkaConfig.TRANSFER_COMPLETED_TOPIC, 0, 0L, transferId, outbox[1]);
        redelivery.headers().add(OutboxEventPublisher.EVENT_ID_HEADER, outbox[0].getBytes(StandardCharsets.UTF_8));
        long before = countAlerts(transferUuid);
        riskAlertConsumer.onTransferCompleted(redelivery);
        assertThat(countAlerts(transferUuid)).isEqualTo(before);

        // Freeze wallet directly from the risk alert
        mockMvc.perform(post("/api/v1/admin/risk-alerts/" + alertId + "/freeze")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIONED"));

        // Monthly PDF statement works and starts with %PDF-1.4
        byte[] pdf = mockMvc.perform(get("/api/v1/transactions/statement.pdf?month=" + YearMonth.now())
                        .header("Authorization", "Bearer " + senderToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf, 0, 8, StandardCharsets.US_ASCII)).isEqualTo("%PDF-1.4");
    }

    @Test
    void webhookDeliveryIsLoggedAndAdminCanReplayItIdempotently() throws Exception {
        String userToken = register("wh-log-" + UUID.randomUUID() + "@example.com");
        String adminToken = registerAdmin("wh-admin-" + UUID.randomUUID() + "@example.com");

        String intentRes = mockMvc.perform(post("/api/v1/topups/card/intents")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "wh-log-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4242424242424242",
                                  "expMonth": 12,
                                  "expYear": 2030,
                                  "cvv": "123",
                                  "holderName": "WH User",
                                  "amount": 150.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String intentId = objectMapper.readTree(intentRes).get("intentId").asString();

        String payload = "{\"eventId\":\"evt_" + UUID.randomUUID() + "\",\"type\":\"payment_intent.succeeded\","
                + "\"intentId\":\"" + intentId + "\",\"failureReason\":null}";
        String sig = WebhookSignature.sign(webhookSecret, Instant.now().getEpochSecond(), payload);
        mockMvc.perform(post("/api/v1/webhooks/payment-gateway")
                        .header("X-Webhook-Signature", sig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        String deliveriesRes = mockMvc.perform(
                        get("/api/v1/admin/webhooks").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].deliveryStatus").value("DELIVERED"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String deliveryId = objectMapper
                .readTree(deliveriesRes)
                .get("items")
                .get(0)
                .get("id")
                .asString();

        mockMvc.perform(post("/api/v1/admin/webhooks/" + deliveryId + "/retry")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attemptCount").value(2));
    }

    @Test
    void replayOfADeclinedPaymentKeepsTheReason() throws Exception {
        String userToken = register("wh-declined-" + UUID.randomUUID() + "@example.com");
        String adminToken = registerAdmin("wh-declined-admin-" + UUID.randomUUID() + "@example.com");
        String intentRes = mockMvc.perform(post("/api/v1/topups/card/intents")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", "wh-declined-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4242424242424242",
                                  "expMonth": 12,
                                  "expYear": 2030,
                                  "cvv": "123",
                                  "holderName": "WH User",
                                  "amount": 150.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String intentId = objectMapper.readTree(intentRes).get("intentId").asString();
        mockMvc.perform(post("/api/v1/topups/card/intents/" + intentId + "/3ds/verify")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulateDecline\":true}"))
                .andExpect(status().isOk());
        UUID deliveryId = jdbcClient
                .sql("SELECT id FROM payment.webhook_deliveries WHERE intent_id = :id")
                .param("id", UUID.fromString(intentId))
                .query(UUID.class)
                .single();

        mockMvc.perform(post("/api/v1/admin/webhooks/" + deliveryId + "/retry")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attemptCount").value(2))
                .andExpect(jsonPath("$.errorMessage").value("Card declined by issuing bank (simulated 3DS failure)."));
    }

    private String register(String email) throws Exception {
        String res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email
                                + "\",\"password\":\"StrongPass123!\",\"fullName\":\"Test User\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(res).get("accessToken").asString();
    }

    private String registerAdmin(String email) throws Exception {
        register(email);
        jdbcClient
                .sql("UPDATE identity.users SET role = 'ADMIN' WHERE email = :email")
                .param("email", email)
                .update();
        String login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(login).get("accessToken").asString();
    }

    private String awaitOpenAlertForTransfer(String adminToken, String transferId) throws Exception {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            String body = mockMvc.perform(get("/api/v1/admin/risk-alerts?status=OPEN&size=100")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            for (var item : objectMapper.readTree(body).get("items")) {
                if (transferId.equals(item.path("transferId").asString())
                        && "HIGH_AMOUNT_RATIO".equals(item.path("ruleCode").asString())) {
                    return item.get("id").asString();
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("No HIGH_AMOUNT_RATIO alert for transfer " + transferId + " within 20s");
    }

    private long countAlerts(UUID transferId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM risk.risk_alerts WHERE transfer_id = :id")
                .param("id", transferId)
                .query(Long.class)
                .single();
    }
}
