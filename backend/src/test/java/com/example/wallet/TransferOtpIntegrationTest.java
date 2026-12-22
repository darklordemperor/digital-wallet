package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Runs with per-transfer codes switched on (the shared test config turns them off). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "wallet.transfer.otp-required=true")
@AutoConfigureMockMvc
class TransferOtpIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";
    private static final Pattern CODE = Pattern.compile("one-time code is (\\d{6})");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TopupUseCase topupUseCase;

    @Test
    void transferNeedsTheEmailedCodeBoundToRecipientAndAmount() throws Exception {
        JsonNode alice = register("otp-alice", "Alice Otp");
        JsonNode bob = register("otp-bob", "Bob Otp");
        String token = alice.get("accessToken").asText();
        topupUseCase.execute(
                UUID.fromString(alice.get("user").get("id").asText()),
                "top-" + UUID.randomUUID(),
                new BigDecimal("1000.00"),
                "req");
        String bobEmail = bob.get("user").get("email").asText();
        Map<String, Object> recipient = Map.of("type", "EMAIL", "value", bobEmail);

        // Without a code the transfer is refused.
        transfer(token, bobEmail, 100.00, null, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OTP_REQUIRED"));

        JsonNode otp = json(perform(token, "/api/v1/transfers/otp", Map.of("recipient", recipient, "amount", 100.00))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("EMAIL"))
                .andExpect(jsonPath("$.maskedEmail").value(org.hamcrest.Matchers.startsWith("o***@"))));
        String challengeId = otp.get("challengeId").asText();
        String code = latestCode(token, otp.get("reference").asText());

        // Wrong code and a different amount are both rejected (and counted).
        String wrong = code.equals("000000") ? "111111" : "000000";
        transfer(token, bobEmail, 100.00, challengeId, wrong)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));
        transfer(token, bobEmail, 999.00, challengeId, code)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));
        assertThat(jdbcClient
                        .sql("SELECT attempts FROM transfer.transfer_otp_challenges WHERE id = :id")
                        .param("id", UUID.fromString(challengeId))
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);

        transfer(token, bobEmail, 100.00, challengeId, code).andExpect(status().isCreated());
        // Single use.
        transfer(token, bobEmail, 100.00, challengeId, code)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OTP_EXPIRED"));
    }

    @Test
    void fiveWrongCodesShouldBurnTheChallenge() throws Exception {
        JsonNode alice = register("otp2-alice", "Alice Otp");
        JsonNode bob = register("otp2-bob", "Bob Otp");
        String token = alice.get("accessToken").asText();
        topupUseCase.execute(
                UUID.fromString(alice.get("user").get("id").asText()),
                "top-" + UUID.randomUUID(),
                new BigDecimal("100.00"),
                "req");
        String bobEmail = bob.get("user").get("email").asText();
        JsonNode otp = json(perform(
                token,
                "/api/v1/transfers/otp",
                Map.of("recipient", Map.of("type", "EMAIL", "value", bobEmail), "amount", 10.00)));
        String challengeId = otp.get("challengeId").asText();
        String code = latestCode(token, otp.get("reference").asText());
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            transfer(token, bobEmail, 10.00, challengeId, wrong).andExpect(status().isForbidden());
        }
        transfer(token, bobEmail, 10.00, challengeId, code)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OTP_EXPIRED"));
    }

    @Test
    void otpRequestShouldRejectSelfAndUnknownRecipients() throws Exception {
        JsonNode alice = register("otp3-alice", "Alice Otp");
        String token = alice.get("accessToken").asText();
        perform(
                        token,
                        "/api/v1/transfers/otp",
                        Map.of("recipient", Map.of("type", "PROMPTPAY_PHONE", "value", "0899999998"), "amount", 5.00))
                .andExpect(status().isNotFound());
        perform(
                        token,
                        "/api/v1/transfers/otp",
                        Map.of(
                                "recipient",
                                Map.of(
                                        "type",
                                        "EMAIL",
                                        "value",
                                        alice.get("user").get("email").asText()),
                                "amount",
                                5.00))
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER_NOT_ALLOWED"));
    }

    private String latestCode(String token, String reference) throws Exception {
        JsonNode mails =
                json(mockMvc.perform(get("/api/v1/mailbox").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                        .andExpect(status().isOk()));
        JsonNode latest = mails.get(0);
        assertThat(latest.get("subject").asText()).contains(reference);
        Matcher matcher = CODE.matcher(latest.get("body").asText());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private ResultActions transfer(String token, String recipientEmail, double amount, String challengeId, String otp)
            throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("recipient", Map.of("type", "EMAIL", "value", recipientEmail));
        body.put("amount", amount);
        if (challengeId != null) {
            body.put("otpChallengeId", challengeId);
        }
        if (otp != null) {
            body.put("otp", otp);
        }
        return mockMvc.perform(post("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", "otp-" + UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions perform(String token, String path, Object body) throws Exception {
        return mockMvc.perform(post(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode register(String prefix, String fullName) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        return json(mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", email, "password", PASSWORD, "fullName", fullName))))
                .andExpect(status().isCreated()));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
