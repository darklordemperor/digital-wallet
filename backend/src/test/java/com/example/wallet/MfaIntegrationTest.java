package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.identity.domain.model.Totp;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class MfaIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TopupUseCase topupUseCase;

    @Test
    void fullTwoFactorLifecycle() throws Exception {
        String email = "mfa-" + UUID.randomUUID() + "@example.com";
        JsonNode alice = register(email, "Alice Mfa");
        String token = alice.get("accessToken").asText();
        UUID aliceId = UUID.fromString(alice.get("user").get("id").asText());
        JsonNode bob = register("mfa-bob-" + UUID.randomUUID() + "@example.com", "Bob Mfa");
        topupUseCase.execute(aliceId, "top-" + UUID.randomUUID(), new BigDecimal("20000.00"), "req");

        perform(get("/api/v1/me/2fa"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        // Set-up returns the secret once; a wrong code does not enable 2FA.
        JsonNode setup = json(perform(post("/api/v1/me/2fa/setup"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otpauthUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/"))));
        byte[] secret = Totp.base32Decode(setup.get("secret").asText());
        long step = Totp.stepAt(Instant.now().getEpochSecond());
        String current = Totp.code(secret, step);
        String wrong = current.equals("000000") ? "111111" : "000000";
        perform(post("/api/v1/me/2fa/enable"), token, Map.of("code", wrong))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_INVALID"));

        JsonNode enabled = json(perform(post("/api/v1/me/2fa/enable"), token, Map.of("code", current))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoveryCodes.length()").value(10)));
        String recovery1 = enabled.get("recoveryCodes").get(0).asText();
        String recovery2 = enabled.get("recoveryCodes").get(1).asText();
        perform(post("/api/v1/me/2fa/setup"), token, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("MFA_ALREADY_ENABLED"));
        assertThat(jdbcClient
                        .sql("SELECT secret_ciphertext FROM identity.user_totp WHERE user_id = :id")
                        .param("id", aliceId)
                        .query(String.class)
                        .single())
                .startsWith("v2:")
                .doesNotContain(setup.get("secret").asText());

        // Password alone no longer signs in.
        JsonNode challenge = json(login(email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.accessToken").doesNotExist()));
        String challengeToken = challenge.get("challengeToken").asText();
        loginMfa(challengeToken, wrong)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"));
        // The enabling code's step is used up; the next step (allowed drift) works once.
        JsonNode session = json(loginMfa(challengeToken, Totp.code(secret, step + 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists()));
        loginMfa(challengeToken, Totp.code(secret, step + 1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));
        String mfaToken = session.get("accessToken").asText();

        // Step-up: large transfers need a code, small ones do not.
        Map<String, Object> big =
                Map.of("recipientEmail", bob.get("user").get("email").asText(), "amount", 15000.00);
        transfer(mfaToken, big)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));
        transfer(
                        mfaToken,
                        Map.of(
                                "recipientEmail",
                                bob.get("user").get("email").asText(),
                                "amount",
                                15000.00,
                                "otp",
                                recovery1))
                .andExpect(status().isCreated());
        transfer(mfaToken, Map.of("recipientEmail", bob.get("user").get("email").asText(), "amount", 50.00))
                .andExpect(status().isCreated());

        // A recovery code works once.
        String secondChallenge = json(login(email)).get("challengeToken").asText();
        loginMfa(secondChallenge, recovery1).andExpect(status().isUnauthorized());

        perform(post("/api/v1/me/2fa/disable"), mfaToken, Map.of("password", "WrongPassword!", "code", recovery2))
                .andExpect(status().isUnprocessableContent());
        perform(post("/api/v1/me/2fa/disable"), mfaToken, Map.of("password", PASSWORD, "code", recovery2))
                .andExpect(status().isNoContent());
        login(email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists());

        assertThat(jdbcClient
                        .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE entity_id = :id"
                                + " AND action IN ('MFA_ENABLED', 'MFA_DISABLED', 'MFA_FAILED')")
                        .param("id", aliceId)
                        .query(Integer.class)
                        .single())
                .isEqualTo(4);
    }

    private ResultActions transfer(String token, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", "mfa-" + UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions login(String email) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))));
    }

    private ResultActions loginMfa(String challengeToken, String code) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login/mfa")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("challengeToken", challengeToken, "code", code))));
    }

    private ResultActions perform(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(builder);
    }

    private JsonNode register(String email, String fullName) throws Exception {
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
