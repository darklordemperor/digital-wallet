package com.example.wallet;

import static com.example.wallet.AuthTestCookies.refreshToken;
import static com.example.wallet.AuthTestCookies.withRefreshToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
class EmailLinksIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";
    private static final String NEW_PASSWORD = "AnotherPassword456!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void forgottenPasswordShouldBeReplacedOnceAndSignOutEverybody() throws Exception {
        String email = newEmail();
        String oldSession = refreshToken(register(email));
        for (int i = 0; i < 5; i++) {
            login(email, "WrongPassword!");
        }
        login(email, PASSWORD).andExpect(status().isLocked());

        forgot(email.toUpperCase());
        JsonNode mail = waitForMail(email, "Set a new password");
        assertThat(mail.get("outside").asBoolean())
                .as("never in the in-app mailbox")
                .isTrue();
        String token = token(mail, "http://localhost:8088/auth/reset#token=");
        assertThat(jdbcClient
                        .sql("SELECT count(*) FROM identity.email_links WHERE token_hash = :token")
                        .param("token", token)
                        .query(Integer.class)
                        .single())
                .as("only the hash is stored")
                .isZero();

        reset(token, "short").andExpect(status().isBadRequest());
        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        // The lock is gone as well: it was the old password that somebody guessed.
        login(email, NEW_PASSWORD).andExpect(status().isOk());
        login(email, PASSWORD).andExpect(status().isUnauthorized());
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), oldSession))
                .andExpect(status().isUnauthorized());
        waitForMail(email, "Your password was changed");

        reset(token, "ThirdPassword789!")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EMAIL_LINK_INVALID"));
        login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void answerShouldNotTellWhetherTheEmailHasAnAccount() throws Exception {
        String known = newEmail();
        register(known);
        String unknown = newEmail();

        forgot(unknown);
        forgot(known);
        waitForMail(known, "Set a new password");

        assertThat(mails(unknown)).isEmpty();
    }

    @Test
    void anInboxShouldNotBeFloodedAndTheFirstLinkShouldStayValid() throws Exception {
        String email = newEmail();
        register(email);
        forgot(email);
        String token = token(waitForMail(email, "Set a new password"), "/auth/reset#token=");

        forgot(email);
        // The next request runs after it in the same executor or beside it, so give it a moment.
        Thread.sleep(500);
        assertThat(mails(email).stream()
                        .filter(mail -> mail.get("subject").asString().equals("Set a new password")))
                .hasSize(1);

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void ofTwoCallsAtOnceOnlyOneShouldUseTheLink() throws Exception {
        String email = newEmail();
        register(email);
        forgot(email);
        String token = token(waitForMail(email, "Set a new password"), "/auth/reset#token=");

        try (var pool = Executors.newFixedThreadPool(4)) {
            Callable<Integer> call =
                    () -> reset(token, NEW_PASSWORD).andReturn().getResponse().getStatus();
            List<Integer> answers = pool.invokeAll(List.of(call, call, call, call)).stream()
                    .map(future -> future.resultNow())
                    .sorted()
                    .toList();
            assertThat(answers).containsExactly(204, 422, 422, 422);
        }
    }

    @Test
    void expiredLinkAndLinkForSomethingElseShouldNotWork() throws Exception {
        String email = newEmail();
        String accessToken = accessToken(register(email));
        String verify = token(waitForMail(email, "Confirm your email address"), "/auth/verify#token=");
        reset(verify, NEW_PASSWORD).andExpect(status().isUnprocessableContent());

        forgot(email);
        String token = token(waitForMail(email, "Set a new password"), "/auth/reset#token=");
        jdbcClient
                .sql("UPDATE identity.email_links SET expires_at = now() - interval '1 second'"
                        + " WHERE purpose = 'RESET_PASSWORD'"
                        + " AND user_id = (SELECT id FROM identity.users WHERE email = :email)")
                .param("email", email)
                .update();
        reset(token, NEW_PASSWORD).andExpect(status().isUnprocessableContent());

        // Neither attempt used up the link for the address.
        expectVerified(accessToken, false);
        verify(verify).andExpect(status().isNoContent());
        expectVerified(accessToken, true);
        verify(verify).andExpect(status().isUnprocessableContent());
    }

    @Test
    void verifiedUserShouldGetNoFurtherLink() throws Exception {
        String email = newEmail();
        String accessToken = accessToken(register(email));
        verify(token(waitForMail(email, "Confirm your email address"), "/auth/verify#token="))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/me/email/verification")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isAccepted());

        assertThat(mails(email)).hasSize(1);
    }

    private static String newEmail() {
        return "link-" + UUID.randomUUID() + "@example.com";
    }

    private MockHttpServletResponse register(String email) throws Exception {
        return mockMvc.perform(json("/api/v1/auth/register", """
                        {"email":"%s","password":"%s","fullName":"Link Test"}
                        """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse();
    }

    private String accessToken(MockHttpServletResponse response) throws Exception {
        return objectMapper
                .readTree(response.getContentAsString())
                .get("accessToken")
                .asString();
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(
                json("/api/v1/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private void forgot(String email) throws Exception {
        mockMvc.perform(json("/api/v1/auth/password/forgot", "{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));
    }

    private ResultActions reset(String token, String newPassword) throws Exception {
        return mockMvc.perform(json(
                "/api/v1/auth/password/reset",
                "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}"));
    }

    private ResultActions verify(String token) throws Exception {
        return mockMvc.perform(json("/api/v1/auth/email/verify", "{\"token\":\"" + token + "\"}"));
    }

    private void expectVerified(String accessToken, boolean verified) throws Exception {
        mockMvc.perform(get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(jsonPath("$.emailVerified").value(verified));
    }

    private static MockHttpServletRequestBuilder json(String path, String body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private JsonNode waitForMail(String email, String subject) {
        return await().until(
                        () -> mails(email).stream()
                                .filter(mail -> mail.get("subject").asString().equals(subject))
                                .findFirst(),
                        Optional::isPresent)
                .orElseThrow();
    }

    private List<JsonNode> mails(String email) {
        return jdbcClient
                .sql("SELECT payload::text FROM shared.outbox_events WHERE event_type = 'wallet.email.requested'"
                        + " AND aggregate_id = (SELECT id FROM identity.users WHERE email = :email)")
                .param("email", email)
                .query(String.class)
                .list()
                .stream()
                .map(OutboxEmails::decrypt)
                .toList();
    }

    private static String token(JsonNode mail, String before) {
        String body = mail.get("body").asString();
        int start = body.indexOf(before) + before.length();
        assertThat(body).contains(before);
        return body.substring(start, body.indexOf('\n', start));
    }
}
