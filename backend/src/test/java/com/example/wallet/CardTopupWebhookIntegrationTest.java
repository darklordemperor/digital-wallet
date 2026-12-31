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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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

    @Test
    void replayOfAnIntentReturnsTheFirstResultEvenIfTheWalletIsFrozenByNow() throws Exception {
        String email = "card-replay-" + UUID.randomUUID() + "@example.com";
        String token = registerUser(email);
        String key = "card-replay-" + UUID.randomUUID();
        String intentId = createIntent(token, key);
        freezeWallet(email);

        mockMvc.perform(intentRequest(token, key))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.intentId").value(intentId));
        mockMvc.perform(intentRequest(token, "card-new-" + UUID.randomUUID()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WALLET_FROZEN"));
    }

    @Test
    void paymentForAFrozenWalletFailsWithAuditAndDeliveryRecord() throws Exception {
        String email = "card-frozen-" + UUID.randomUUID() + "@example.com";
        String token = registerUser(email);
        UUID intentId = UUID.fromString(createIntent(token, "card-frozen-" + UUID.randomUUID()));
        freezeWallet(email);

        String payload = "{\"eventId\":\"evt_" + UUID.randomUUID() + "\",\"type\":\"payment_intent.succeeded\","
                + "\"intentId\":\"" + intentId + "\",\"failureReason\":null}";
        mockMvc.perform(post("/api/v1/webhooks/payment-gateway")
                        .header(
                                "X-Webhook-Signature",
                                WebhookSignature.sign(
                                        webhookSecret, Instant.now().getEpochSecond(), payload))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.balanceAfter").value(0));

        assertThat(jdbcClient
                        .sql("SELECT metadata ->> 'reason' FROM audit.audit_logs"
                                + " WHERE action = 'CARD_TOPUP_FAILED' AND entity_id = :id")
                        .param("id", intentId)
                        .query(String.class)
                        .list())
                .containsExactly("Wallet is frozen.");
        assertThat(jdbcClient
                        .sql("SELECT error_message FROM payment.webhook_deliveries WHERE intent_id = :id")
                        .param("id", intentId)
                        .query(String.class)
                        .list())
                .containsExactly("Wallet is frozen.");
    }

    @Test
    void fifthWrongCodeEndsTheIntentAndEveryAttemptIsKept() throws Exception {
        String token = registerUser("card-otp-" + UUID.randomUUID() + "@example.com");
        String intentId = createIntent(token, "card-otp-" + UUID.randomUUID());

        for (int attempt = 1; attempt <= 5; attempt++) {
            verifyRequest(token, intentId, "wrong")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("OTP_INVALID"));
            assertThat(jdbcClient
                            .sql("SELECT otp_attempts FROM payment.card_topup_intents WHERE id = :id")
                            .param("id", UUID.fromString(intentId))
                            .query(Integer.class)
                            .single())
                    .isEqualTo(attempt);
        }

        // Now even the right code does not help.
        verifyRequest(token, intentId, readLatestOtp())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"));
    }

    @Test
    void expiredCodeEndsTheIntent() throws Exception {
        String token = registerUser("card-expired-" + UUID.randomUUID() + "@example.com");
        String intentId = createIntent(token, "card-expired-" + UUID.randomUUID());
        jdbcClient
                .sql("UPDATE payment.card_topup_intents SET expires_at = NOW() - INTERVAL '1 minute' WHERE id = :id")
                .param("id", UUID.fromString(intentId))
                .update();

        verifyRequest(token, intentId, readLatestOtp())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OTP_EXPIRED"));

        mockMvc.perform(get("/api/v1/topups/card/intents/" + intentId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test
    void sameKeyForAnotherAmountIsAConflict() throws Exception {
        String token = registerUser("card-conflict-" + UUID.randomUUID() + "@example.com");
        String key = "card-conflict-" + UUID.randomUUID();
        createIntent(token, key);

        mockMvc.perform(intentRequest(token, key, "200.00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
    }

    private ResultActions verifyRequest(String token, String intentId, String otp) throws Exception {
        return mockMvc.perform(post("/api/v1/topups/card/intents/" + intentId + "/3ds/verify")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"otp\":\"" + otp + "\"}"));
    }

    private String createIntent(String token, String idempotencyKey) throws Exception {
        String res = mockMvc.perform(intentRequest(token, idempotencyKey))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(res).get("intentId").asString();
    }

    private static MockHttpServletRequestBuilder intentRequest(String token, String idempotencyKey) {
        return intentRequest(token, idempotencyKey, "100.00");
    }

    private static MockHttpServletRequestBuilder intentRequest(String token, String idempotencyKey, String amount) {
        return post("/api/v1/topups/card/intents")
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "cardNumber": "4242424242424242",
                          "expMonth": 12,
                          "expYear": 2030,
                          "cvv": "123",
                          "holderName": "Card Tester",
                          "amount": %s
                        }
                        """.formatted(amount));
    }

    private void freezeWallet(String email) {
        jdbcClient
                .sql("UPDATE ledger.wallets SET status = 'FROZEN'"
                        + " WHERE user_id = (SELECT id FROM identity.users WHERE email = :email)")
                .param("email", email)
                .update();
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
        String body = OutboxEmails.latestBody(jdbcClient, subject -> true);
        Matcher m = OTP_PATTERN.matcher(body);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
