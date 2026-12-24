package com.example.wallet;

import static com.example.wallet.AuthTestCookies.refreshToken;
import static com.example.wallet.AuthTestCookies.withRefreshToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.List;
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
        MvcResult session = register("logout-" + UUID.randomUUID() + "@example.com");
        String refreshToken = refreshToken(session.getResponse());
        UUID userId = userId(session);

        mockMvc.perform(withRefreshToken(post("/api/v1/auth/logout"), refreshToken))
                .andExpect(status().isNoContent());
        // Second logout with the same token, and one with an unknown token, are both silent no-ops.
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/logout"), refreshToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/logout"), "unknown-token"))
                .andExpect(status().isNoContent());

        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), refreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        assertThat(countAudit(userId, "USER_LOGGED_OUT")).isEqualTo(1);
    }

    @Test
    void renewingShouldKeepTheStartOfTheSessionAndStopAtItsEnd() throws Exception {
        MvcResult session = register("longest-" + UUID.randomUUID() + "@example.com");
        UUID userId = userId(session);
        moveSessionStart(userId, "11 hours 59 minutes");

        MvcResult renewed = mockMvc.perform(
                        withRefreshToken(post("/api/v1/auth/refresh"), refreshToken(session.getResponse())))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(jdbcClient
                        .sql("SELECT expires_at < now() + interval '2 minutes' FROM identity.refresh_tokens"
                                + " WHERE user_id = :userId AND revoked_at IS NULL")
                        .param("userId", userId)
                        .query(Boolean.class)
                        .single())
                .as("the new token ends with the session")
                .isTrue();

        moveSessionStart(userId, "1 minute");
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), refreshToken(renewed.getResponse())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    private void moveSessionStart(UUID userId, String back) {
        jdbcClient
                .sql("UPDATE identity.refresh_tokens"
                        + " SET session_started_at = session_started_at - CAST(:back AS interval)"
                        + " WHERE user_id = :userId")
                .param("back", back)
                .param("userId", userId)
                .update();
    }

    @Test
    void sessionCookiesShouldBeHiddenFromScriptsAndNeverInTheBody() throws Exception {
        MvcResult session = register("cookie-" + UUID.randomUUID() + "@example.com");

        assertThat(objectMapper
                        .readTree(session.getResponse().getContentAsString())
                        .has("refreshToken"))
                .isFalse();
        assertThat(session.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(cookie -> assertThat(cookie)
                        .startsWith("wallet_refresh_token=")
                        .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth", "Max-Age="))
                // Readable by the page on purpose, and only useful together with the other cookie.
                .anySatisfy(cookie -> assertThat(cookie)
                        .startsWith("XSRF-TOKEN=")
                        .contains("Secure", "Path=/", "Max-Age=")
                        .doesNotContain("HttpOnly"));
        // MockHttpServletResponse leaves this attribute out of the header; e2e/session.spec.ts checks the real one.
        assertThat(session.getResponse().getCookie("XSRF-TOKEN").getAttribute("SameSite"))
                .isEqualTo("Strict");
    }

    @Test
    void callsWithABearerTokenShouldKeepTheCsrfCookie() throws Exception {
        MvcResult session = register("keep-" + UUID.randomUUID() + "@example.com");
        String accessToken = objectMapper
                .readTree(session.getResponse().getContentAsString())
                .get("accessToken")
                .asText();

        MvcResult result = mockMvc.perform(get("/api/v1/wallets/me")
                        .cookie(session.getResponse().getCookie("XSRF-TOKEN"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }

    @Test
    void cookieWithoutTheCsrfHeaderShouldBeRejectedAndChangeNothing() throws Exception {
        MvcResult session = register("csrf-" + UUID.randomUUID() + "@example.com");
        Cookie refresh = session.getResponse().getCookie("wallet_refresh_token");
        Cookie csrf = session.getResponse().getCookie("XSRF-TOKEN");

        for (String path : List.of("/api/v1/auth/refresh", "/api/v1/auth/logout")) {
            mockMvc.perform(post(path).cookie(refresh, csrf))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            mockMvc.perform(post(path).cookie(refresh, csrf).header("X-XSRF-TOKEN", "guess"))
                    .andExpect(status().isForbidden());
        }

        // The token is still valid, and works with the real CSRF token from the same response.
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refresh, csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isOk());
    }

    @Test
    void logoutShouldClearBothCookiesEvenWithoutASession() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new Cookie("XSRF-TOKEN", "csrf"))
                        .header("X-XSRF-TOKEN", "csrf"))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .hasSize(2)
                .allSatisfy(cookie -> assertThat(cookie).contains("Max-Age=0"));
    }

    @Test
    void refreshWithoutACookieShouldBeUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("XSRF-TOKEN", "csrf"))
                        .header("X-XSRF-TOKEN", "csrf"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void reusingRotatedRefreshTokenShouldRevokeWholeTokenFamily() throws Exception {
        MvcResult session = register("reuse-" + UUID.randomUUID() + "@example.com");
        String firstToken = refreshToken(session.getResponse());
        UUID userId = userId(session);

        // Legitimate rotation: first -> second.
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), firstToken))
                .andExpect(status().isOk());
        // The browser never got that answer and asks again right away.
        MvcResult rotated = mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), firstToken))
                .andExpect(status().isOk())
                .andReturn();
        String secondToken = refreshToken(rotated.getResponse());
        endGracePeriod(userId);

        // Attacker replays the old token -> 401 and every active token of the user is revoked.
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), firstToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        // The legitimate holder's newer token no longer works either.
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), secondToken))
                .andExpect(status().isUnauthorized());

        Long active = jdbcClient
                .sql("SELECT COUNT(*) FROM identity.refresh_tokens WHERE user_id = :userId AND revoked_at IS NULL")
                .param("userId", userId)
                .query(Long.class)
                .single();
        assertThat(active).isZero();
        assertThat(countAudit(userId, "REFRESH_TOKEN_REUSE_DETECTED")).isGreaterThanOrEqualTo(1);
    }

    /** Makes the rotations of this user look older than the few seconds in which the old token still works. */
    private void endGracePeriod(UUID userId) {
        jdbcClient
                .sql("UPDATE identity.refresh_tokens SET revoked_at = revoked_at - INTERVAL '1 minute'"
                        + " WHERE user_id = :userId")
                .param("userId", userId)
                .update();
    }

    private UUID userId(MvcResult session) throws Exception {
        JsonNode body = objectMapper.readTree(session.getResponse().getContentAsString());
        return UUID.fromString(body.get("user").get("id").asText());
    }

    private MvcResult register(String email) throws Exception {
        String body = """
                {"email": "%s", "password": "%s", "fullName": "Token Tester"}
                """.formatted(email, PASSWORD);
        return mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private long countAudit(UUID userId, String action) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE actor_user_id = :userId AND action = :action")
                .param("userId", userId)
                .param("action", action)
                .query(Long.class)
                .single();
    }
}
