package com.example.wallet;

import static com.example.wallet.AuthTestCookies.refreshToken;
import static com.example.wallet.AuthTestCookies.withRefreshToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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
class AccountSecurityIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void fiveWrongPasswordsShouldLockAccountEvenForTheRightPassword() throws Exception {
        String email = "lock-" + UUID.randomUUID() + "@example.com";
        UUID userId = userId(register(email));

        for (int i = 0; i < 4; i++) {
            login(email, "WrongPassword!")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        login(email, "WrongPassword!")
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // Locked: even the correct password is refused without being checked.
        login(email, PASSWORD).andExpect(status().isLocked());

        assertThat(countAudit(userId, "LOGIN_FAILED")).isEqualTo(5);
        assertThat(countAudit(userId, "ACCOUNT_LOCKED")).isEqualTo(1);

        // Once the lock has expired the account works again and the counter is cleared.
        jdbcClient
                .sql("UPDATE identity.users SET locked_until = NOW() - INTERVAL '1 second' WHERE id = :id")
                .param("id", userId)
                .update();
        login(email, PASSWORD).andExpect(status().isOk());
        assertThat(jdbcClient
                        .sql("SELECT failed_login_count FROM identity.users WHERE id = :id")
                        .param("id", userId)
                        .query(Integer.class)
                        .single())
                .isZero();
    }

    @Test
    void successfulLoginShouldResetFailedAttemptCounter() throws Exception {
        String email = "reset-" + UUID.randomUUID() + "@example.com";
        register(email);

        for (int i = 0; i < 4; i++) {
            login(email, "WrongPassword!").andExpect(status().isUnauthorized());
        }
        login(email, PASSWORD).andExpect(status().isOk());
        // Four more failures would have locked the account if the counter had not been reset.
        for (int i = 0; i < 4; i++) {
            login(email, "WrongPassword!").andExpect(status().isUnauthorized());
        }
        login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unknownEmailShouldGetTheSameGenericError() throws Exception {
        login("nobody-" + UUID.randomUUID() + "@example.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void changePasswordShouldRevokeSessionsAndAcceptOnlyTheNewPassword() throws Exception {
        String email = "pw-" + UUID.randomUUID() + "@example.com";
        JsonNode session = register(email);
        UUID userId = userId(session);
        String accessToken = session.get("accessToken").asText();
        String refreshToken = refreshToken(login(email, PASSWORD).andReturn().getResponse());
        String newPassword = "AnotherStrongPass456!";

        changePassword(accessToken, PASSWORD, newPassword).andExpect(status().isNoContent());

        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), refreshToken))
                .andExpect(status().isUnauthorized());
        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, newPassword).andExpect(status().isOk());
        assertThat(countAudit(userId, "PASSWORD_CHANGED")).isEqualTo(1);
    }

    @Test
    void changePasswordShouldRejectWrongCurrentUnchangedAndAnonymous() throws Exception {
        JsonNode session = register("pw-bad-" + UUID.randomUUID() + "@example.com");
        String accessToken = session.get("accessToken").asText();

        changePassword(accessToken, "NotMyPassword!", "AnotherStrongPass456!")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_INCORRECT"));
        changePassword(accessToken, PASSWORD, PASSWORD)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));
        changePassword(accessToken, PASSWORD, "short").andExpect(status().isBadRequest());
        mockMvc.perform(json(
                        post("/api/v1/me/password"),
                        "{\"currentPassword\":\"x\",\"newPassword\":\"AnotherStrongPass456!\"}"))
                .andExpect(status().isUnauthorized());
    }

    private JsonNode register(String email) throws Exception {
        String body = objectMapper.writeValueAsString(
                java.util.Map.of("email", email, "password", PASSWORD, "fullName", "Account Test"));
        String response = mockMvc.perform(json(post("/api/v1/auth/register"), body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response);
    }

    private ResultActions login(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of("email", email, "password", password));
        return mockMvc.perform(json(post("/api/v1/auth/login"), body));
    }

    private ResultActions changePassword(String accessToken, String current, String next) throws Exception {
        String body =
                objectMapper.writeValueAsString(java.util.Map.of("currentPassword", current, "newPassword", next));
        return mockMvc.perform(
                json(post("/api/v1/me/password"), body).header("Authorization", "Bearer " + accessToken));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static UUID userId(JsonNode session) {
        return UUID.fromString(session.get("user").get("id").asText());
    }

    private int countAudit(UUID userId, String action) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE entity_id = :id AND action = :action")
                .param("id", userId)
                .param("action", action)
                .query(Integer.class)
                .single();
    }
}
