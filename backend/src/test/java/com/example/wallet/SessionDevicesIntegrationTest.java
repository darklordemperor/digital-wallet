package com.example.wallet;

import static com.example.wallet.AuthTestCookies.refreshToken;
import static com.example.wallet.AuthTestCookies.withRefreshToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SessionDevicesIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    private record Device(String accessToken, String refreshToken) {}

    @Test
    void signingOutOneDeviceShouldEndItsTokensAtOnceAndLeaveTheOthers() throws Exception {
        String email = "devices-" + UUID.randomUUID() + "@example.com";
        Device phone = signIn("register", email, "Phone");
        Device laptop = signIn("login", email, "Laptop");

        JsonNode sessions = json(as(get("/api/v1/me/sessions"), laptop).andExpect(status().isOk()));
        assertThat(sessions).hasSize(2);
        JsonNode phoneSession = sessions.get(0).get("current").asBoolean() ? sessions.get(1) : sessions.get(0);
        assertThat(phoneSession.get("userAgent").asText()).isEqualTo("Phone");
        assertThat(phoneSession.get("current").asBoolean()).isFalse();

        String path = "/api/v1/me/sessions/" + phoneSession.get("id").asText();
        as(delete(path), laptop).andExpect(status().isNoContent());

        // The access token has not expired, but its session is over.
        as(get("/api/v1/wallets/me"), phone).andExpect(status().isUnauthorized());
        refresh(phone.refreshToken(), null).andExpect(status().isUnauthorized());
        // That call is no theft: the laptop stays signed in.
        as(get("/api/v1/wallets/me"), laptop).andExpect(status().isOk());
        refresh(laptop.refreshToken(), null).andExpect(status().isOk());
        as(delete(path), laptop)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
    }

    @Test
    void sessionOfSomebodyElseShouldNotBeFound() throws Exception {
        Device alice = signIn("register", "own-" + UUID.randomUUID() + "@example.com", "Alice");
        Device mallory = signIn("register", "other-" + UUID.randomUUID() + "@example.com", "Mallory");
        String id = json(as(get("/api/v1/me/sessions"), alice)).get(0).get("id").asText();

        as(delete("/api/v1/me/sessions/" + id), mallory).andExpect(status().isNotFound());

        as(get("/api/v1/wallets/me"), alice).andExpect(status().isOk());
    }

    @Test
    void signingOutTheOthersShouldKeepThisDeviceAlsoAfterRenewals() throws Exception {
        String email = "others-" + UUID.randomUUID() + "@example.com";
        Device phone = signIn("register", email, "Phone");
        Device laptop = signIn("login", email, "Laptop");
        MockHttpServletResponse renewed = refresh(laptop.refreshToken(), "0")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

        // The access token from before the renewal belongs to the same session.
        as(delete("/api/v1/me/sessions"), laptop).andExpect(status().isNoContent());

        as(get("/api/v1/wallets/me"), phone).andExpect(status().isUnauthorized());
        JsonNode left = json(as(get("/api/v1/me/sessions"), laptop).andExpect(status().isOk()));
        assertThat(left).hasSize(1);
        assertThat(left.get(0).get("userAgent").asText()).isEqualTo("Laptop");
        refresh(refreshToken(renewed), "0").andExpect(status().isOk());
    }

    @Test
    void idleSessionShouldEndOnTheServer() throws Exception {
        String email = "idle-" + UUID.randomUUID() + "@example.com";
        Device device = signIn("register", email, "Browser");
        // The page was open all the time and says nobody has touched it for 16 minutes.
        moveLastActivity(email, "16 minutes");

        refresh(device.refreshToken(), "960").andExpect(status().isUnauthorized());

        // Too late to claim the opposite.
        refresh(device.refreshToken(), "0").andExpect(status().isUnauthorized());
        as(get("/api/v1/wallets/me"), device).andExpect(status().isUnauthorized());

        // This one was closed. Nothing was heard from it, so its own word does not count.
        Device closed = signIn("login", email, "Browser");
        moveLastActivity(email, "31 minutes");
        refresh(closed.refreshToken(), "0").andExpect(status().isUnauthorized());
        assertThat(jdbcClient
                        .sql("SELECT count(*) FROM audit.audit_logs a JOIN identity.users u ON u.id = a.actor_user_id"
                                + " WHERE u.email = :email AND a.action = 'SESSION_IDLE_ENDED'")
                        .param("email", email)
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
    }

    @Test
    void activeUserShouldStaySignedInAfterAPause() throws Exception {
        String email = "pause-" + UUID.randomUUID() + "@example.com";
        Device device = signIn("register", email, "Browser");
        moveLastActivity(email, "24 minutes");

        refresh(device.refreshToken(), "5").andExpect(status().isOk());
    }

    private void moveLastActivity(String email, String back) {
        jdbcClient
                .sql("UPDATE identity.refresh_tokens SET last_active_at = last_active_at - CAST(:back AS interval)"
                        + " WHERE user_id = (SELECT id FROM identity.users WHERE email = :email)")
                .param("back", back)
                .param("email", email)
                .update();
    }

    private Device signIn(String path, String email, String userAgent) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post("/api/v1/auth/" + path)
                        .header(HttpHeaders.USER_AGENT, userAgent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","fullName":"Device Test"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().is2xxSuccessful())
                .andReturn()
                .getResponse();
        return new Device(
                objectMapper
                        .readTree(response.getContentAsString())
                        .get("accessToken")
                        .asText(),
                refreshToken(response));
    }

    private ResultActions refresh(String token, String idleSeconds) throws Exception {
        MockHttpServletRequestBuilder request = withRefreshToken(post("/api/v1/auth/refresh"), token);
        return mockMvc.perform(idleSeconds == null ? request : request.header("X-Idle-Seconds", idleSeconds));
    }

    private ResultActions as(MockHttpServletRequestBuilder request, Device device) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + device.accessToken()));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
