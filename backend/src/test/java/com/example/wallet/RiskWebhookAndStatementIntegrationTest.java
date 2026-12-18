package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.domain.model.WebhookSignature;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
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

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Authorization", "Bearer " + senderToken)
                        .header("Idempotency-Key", "risk-tx-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"" + recipientEmail + "\",\"amount\":41000.00}"))
                .andExpect(status().isCreated());

        String alertsRes = mockMvc.perform(
                        get("/api/v1/admin/risk-alerts?status=OPEN").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].ruleCode").value("HIGH_AMOUNT_RATIO"))
                .andExpect(jsonPath("$.items[0].severity").value("HIGH"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String alertId =
                objectMapper.readTree(alertsRes).get("items").get(0).get("id").asString();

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
                .sql("UPDATE users SET role = 'ADMIN' WHERE email = :email")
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
}
