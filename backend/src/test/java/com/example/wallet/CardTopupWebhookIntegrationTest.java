package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.domain.model.WebhookSignature;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
class CardTopupWebhookIntegrationTest {

    private static final Pattern OTP_PATTERN = Pattern.compile("one-time code is (\\d{6})");

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${wallet.payment-gateway.webhook-secret:dev-only-webhook-secret-change-in-prod}")
    private String webhookSecret;

    @Test
    void fullCardTopup3dsFlowCreditsWalletSavesMaskedCardAndSupportsSavedCardReuse() throws Exception {
        String token = registerUser("card-3ds-" + UUID.randomUUID() + "@example.com");

        // 1. Initiate card top-up (PENDING_3DS; balance must still be 0.00)
        String intentRes = mockMvc.perform(post("/api/v1/topups/card/intents")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "card-intent-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4242 4242 4242 4242",
                                  "expMonth": 12,
                                  "expYear": 2030,
                                  "cvv": "123",
                                  "holderName": "Alice Cardholder",
                                  "amount": 500.00,
                                  "saveCard": true,
                                  "nickname": "My Visa"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_3DS"))
                .andExpect(jsonPath("$.cardBrand").value("VISA"))
                .andExpect(jsonPath("$.cardLast4").value("4242"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String intentId = objectMapper.readTree(intentRes).get("intentId").asString();

        mockMvc.perform(get("/api/v1/wallets/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0));

        // 2. Read the 3DS OTP from the email that waits for the notification service
        String otp = readLatestOtp();

        // 3. Verify 3DS OTP -> signed webhook credits wallet and saves masked card
        mockMvc.perform(post("/api/v1/topups/card/intents/" + intentId + "/3ds/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.balanceAfter").value(500.00))
                .andExpect(jsonPath("$.providerEventId").isNotEmpty());

        // 4. Saved card is masked (no PAN/CVV) and usable for a second top-up
        String cardsRes = mockMvc.perform(get("/api/v1/cards").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].brand").value("VISA"))
                .andExpect(jsonPath("$[0].last4").value("4242"))
                .andExpect(jsonPath("$[0].nickname").value("My Visa"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String savedCardId = objectMapper.readTree(cardsRes).get(0).get("id").asString();

        String secondIntent = mockMvc.perform(post("/api/v1/topups/card/intents")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "card-saved-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"savedCardId\":\"" + savedCardId + "\",\"cvv\":\"456\",\"amount\":250.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_3DS"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String secondIntentId =
                objectMapper.readTree(secondIntent).get("intentId").asString();
        String secondOtp = readLatestOtp();

        mockMvc.perform(post("/api/v1/topups/card/intents/" + secondIntentId + "/3ds/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + secondOtp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.balanceAfter").value(750.00));

        mockMvc.perform(delete("/api/v1/cards/" + savedCardId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void webhookRejectsInvalidSignatureAndDeduplicatesReplays() throws Exception {
        String token = registerUser("card-wh-" + UUID.randomUUID() + "@example.com");

        String intentRes = mockMvc.perform(post("/api/v1/topups/card/intents")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "card-wh-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "5555555555554444",
                                  "expMonth": 11,
                                  "expYear": 2030,
                                  "cvv": "999",
                                  "holderName": "Bob Webhook",
                                  "amount": 300.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String intentId = objectMapper.readTree(intentRes).get("intentId").asString();

        String payload = "{\"eventId\":\"evt_" + UUID.randomUUID() + "\",\"type\":\"payment_intent.succeeded\","
                + "\"intentId\":\"" + intentId + "\",\"failureReason\":null}";

        // Invalid signature -> 401
        mockMvc.perform(post("/api/v1/webhooks/payment-gateway")
                        .header("X-Webhook-Signature", "t=" + Instant.now().getEpochSecond() + ",v1=deadbeef")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        // Valid HMAC signature -> credits wallet once
        String validSig = WebhookSignature.sign(webhookSecret, Instant.now().getEpochSecond(), payload);
        mockMvc.perform(post("/api/v1/webhooks/payment-gateway")
                        .header("X-Webhook-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.balanceAfter").value(300.00));

        // Duplicate replay -> 200 OK, balance remains 300.00
        mockMvc.perform(post("/api/v1/webhooks/payment-gateway")
                        .header("X-Webhook-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));

        mockMvc.perform(get("/api/v1/wallets/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(300.00));
    }

    @Test
    void simulatedDeclineMarksIntentFailedWithoutCrediting() throws Exception {
        String token = registerUser("card-dec-" + UUID.randomUUID() + "@example.com");

        String intentRes = mockMvc.perform(post("/api/v1/topups/card/intents")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "card-dec-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cardNumber": "4242424242424242",
                                  "expMonth": 12,
                                  "expYear": 2030,
                                  "cvv": "123",
                                  "holderName": "Decline User",
                                  "amount": 100.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String intentId = objectMapper.readTree(intentRes).get("intentId").asString();

        mockMvc.perform(post("/api/v1/topups/card/intents/" + intentId + "/3ds/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulateDecline\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").isNotEmpty());

        mockMvc.perform(get("/api/v1/wallets/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0));
    }

    private String registerUser(String email) throws Exception {
        String res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email
                                + "\",\"password\":\"StrongPass123!\",\"fullName\":\"Card Tester\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(res).get("accessToken").asString();
    }

    private String readLatestOtp() {
        String body = jdbcClient
                .sql("SELECT payload ->> 'body' FROM shared.outbox_events"
                        + " WHERE event_type = 'wallet.email.requested' ORDER BY created_at DESC LIMIT 1")
                .query(String.class)
                .single();
        Matcher m = OTP_PATTERN.matcher(body);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
