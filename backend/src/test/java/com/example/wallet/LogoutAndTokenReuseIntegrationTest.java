package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class LogoutAndTokenReuseIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void logoutShouldRevokeRefreshTokenAndBeIdempotent() throws Exception {
        JsonNode session = register("logout-" + UUID.randomUUID() + "@example.com");
        String refreshToken = session.get("refreshToken").asText();
        UUID userId = UUID.fromString(session.get("user").get("id").asText());

        postJson("/api/v1/auth/logout", refreshBody(refreshToken)).andExpect(status().isNoContent());
        // Second logout with the same token, and one with an unknown token, are both silent no-ops.
        postJson("/api/v1/auth/logout", refreshBody(refreshToken)).andExpect(status().isNoContent());
        postJson("/api/v1/auth/logout", refreshBody("unknown-token")).andExpect(status().isNoContent());

        postJson("/api/v1/auth/refresh", refreshBody(refreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        assertThat(countAudit(userId, "USER_LOGGED_OUT")).isEqualTo(1);
    }

    @Test
    void logoutShouldRejectBlankToken() throws Exception {
        postJson("/api/v1/auth/logout", refreshBody("")).andExpect(status().isBadRequest());
    }

    @Test
    void reusingRotatedRefreshTokenShouldRevokeWholeTokenFamily() throws Exception {
        JsonNode session = register("reuse-" + UUID.randomUUID() + "@example.com");
        String firstToken = session.get("refreshToken").asText();
        UUID userId = UUID.fromString(session.get("user").get("id").asText());

        // Legitimate rotation: first -> second.
        MvcResult rotated = postJson("/api/v1/auth/refresh", refreshBody(firstToken))
                .andExpect(status().isOk())
                .andReturn();
        String secondToken = objectMapper
                .readTree(rotated.getResponse().getContentAsString())
                .get("refreshToken")
                .asText();

        // Attacker replays the old token -> 401 and every active token of the user is revoked.
        postJson("/api/v1/auth/refresh", refreshBody(firstToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        // The legitimate holder's newer token no longer works either.
        postJson("/api/v1/auth/refresh", refreshBody(secondToken)).andExpect(status().isUnauthorized());

        Long active = jdbcClient
                .sql("SELECT COUNT(*) FROM refresh_tokens WHERE user_id = :userId AND revoked_at IS NULL")
                .param("userId", userId)
                .query(Long.class)
                .single();
        assertThat(active).isZero();
        assertThat(countAudit(userId, "REFRESH_TOKEN_REUSE_DETECTED")).isGreaterThanOrEqualTo(1);
    }

    private JsonNode register(String email) throws Exception {
        String body = """
                {"email": "%s", "password": "%s", "fullName": "Token Tester"}
                """.formatted(email, PASSWORD);
        MvcResult result = postJson("/api/v1/auth/register", body)
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private org.springframework.test.web.servlet.ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String refreshBody(String token) {
        return "{\"refreshToken\": \"" + token + "\"}";
    }

    private long countAudit(UUID userId, String action) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM audit_logs WHERE actor_user_id = :userId AND action = :action")
                .param("userId", userId)
                .param("action", action)
                .query(Long.class)
                .single();
    }
}
