package com.example.wallet;

import static com.example.wallet.AuthTestCookies.refreshToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class PasskeyIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    private String email;
    private String accessToken;
    private SoftwarePasskey device;
    private String userHandle;

    @BeforeEach
    void userWithPasskey() throws Exception {
        email = "passkey-" + UUID.randomUUID() + "@example.com";
        JsonNode user = json(call(
                        "/api/v1/auth/register",
                        null,
                        Map.of("email", email, "password", PASSWORD, "fullName", "Pass Key"))
                .andExpect(status().isCreated()));
        accessToken = user.get("accessToken").asString();
        device = new SoftwarePasskey();
        JsonNode options = creationOptions();
        userHandle = options.at("/user/id").asString();
        add(device, options.get("challenge").asString()).andExpect(status().isNoContent());
    }

    @Test
    void aPasskeyShouldSignInWithoutEmailPasswordOrCode() throws Exception {
        for (int i = 0; i < 5; i++) {
            call("/api/v1/auth/login", null, Map.of("email", email, "password", "WrongPassword!"));
        }

        MockHttpServletResponse response = signIn(device, challenge())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn()
                .getResponse();

        assertThat(refreshToken(response)).isNotBlank();
        String token = objectMapper
                .readTree(response.getContentAsString())
                .get("accessToken")
                .asString();
        mockMvc.perform(get("/api/v1/me/passkeys").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("My phone"))
                .andExpect(jsonPath("$[0].lastUsedAt").isNotEmpty());
    }

    @Test
    void theSameAnswerShouldNotWorkTwice() throws Exception {
        device.counter++;
        Map<String, Object> answer = device.sign(challenge(), userHandle);
        call("/api/v1/auth/passkey", null, Map.of("credential", answer)).andExpect(status().isOk());
        rejected(call("/api/v1/auth/passkey", null, Map.of("credential", answer)));
    }

    @Test
    void anAnswerForAnotherSiteShouldBeRejected() throws Exception {
        // A copy of this site passes our challenge on, but the browser writes the address of the copy into the answer.
        device.origin = "http://localhost.example.com";
        rejected(signIn(device, challenge()));

        device.origin = "http://localhost:8088";
        device.domain = "example.com";
        rejected(signIn(device, challenge()));
    }

    @Test
    void aDeviceThatDidNotCheckItsUserShouldBeRejected() throws Exception {
        device.verifiesUser = false;
        rejected(signIn(device, challenge()));
    }

    @Test
    void aCopiedKeyShouldBeNoticedByItsCounter() throws Exception {
        device.counter = 10;
        signIn(device, challenge()).andExpect(status().isOk());
        device.counter = 8;
        rejected(signIn(device, challenge()));
    }

    @Test
    void anotherKeyWithTheSameIdShouldBeRejected() throws Exception {
        SoftwarePasskey forged = new SoftwarePasskey();
        System.arraycopy(device.id, 0, forged.id, 0, device.id.length);
        forged.counter = 5;
        rejected(signIn(forged, challenge()));

        rejected(signIn(new SoftwarePasskey(), challenge()));
    }

    @Test
    void expiredOrInventedOrForeignChallengesShouldBeRejected() throws Exception {
        rejected(signIn(device, "aW52ZW50ZWQtY2hhbGxlbmdl"));

        String expired = challenge();
        jdbcClient
                .sql("UPDATE identity.passkey_challenges SET expires_at = now() - interval '1 second'")
                .update();
        rejected(signIn(device, expired));

        // Made for adding a passkey.
        rejected(signIn(device, creationOptions().get("challenge").asString()));
        // And the other way round: anybody can get a challenge for signing in.
        rejected(add(new SoftwarePasskey(), challenge()));
    }

    @Test
    void nonsenseShouldBeRejectedWithoutAnError() throws Exception {
        rejected(call("/api/v1/auth/passkey", null, Map.of("credential", Map.of("id", "x"))));
        rejected(call("/api/v1/auth/passkey", null, Map.of("credential", Map.of("response", 5))));
        Map<String, Object> incomplete = Map.of("id", "eA", "rawId", "eA", "type", "public-key", "response", Map.of());
        rejected(call("/api/v1/auth/passkey", null, Map.of("credential", incomplete)));
        call("/api/v1/auth/passkey", null, Map.of()).andExpect(status().isBadRequest());
    }

    @Test
    void addingShouldNeedThePasswordAndRemovingTheOwner() throws Exception {
        call("/api/v1/me/passkeys/options", accessToken, Map.of("password", "WrongPassword!"))
                .andExpect(status().is4xxClientError());

        JsonNode options = creationOptions();
        assertThat(options.at("/excludeCredentials").size()).isEqualTo(1);
        rejected(add(device, options.get("challenge").asString()));

        UUID id = jdbcClient
                .sql("SELECT p.id FROM identity.passkeys p WHERE credential_id = :id")
                .param("id", device.id)
                .query(UUID.class)
                .single();
        String stranger = json(call(
                        "/api/v1/auth/register",
                        null,
                        Map.of("email", "s-" + email, "password", PASSWORD, "fullName", "Stranger")))
                .get("accessToken")
                .asString();
        remove(id, stranger).andExpect(status().isNotFound());
        remove(id, accessToken).andExpect(status().isNoContent());
        rejected(signIn(device, challenge()));
    }

    private JsonNode creationOptions() throws Exception {
        return json(call("/api/v1/me/passkeys/options", accessToken, Map.of("password", PASSWORD))
                .andExpect(status().isOk()));
    }

    private ResultActions add(SoftwarePasskey passkey, String challenge) throws Exception {
        return call(
                "/api/v1/me/passkeys",
                accessToken,
                Map.of("name", "My phone", "credential", passkey.create(challenge)));
    }

    private String challenge() throws Exception {
        return json(call("/api/v1/auth/passkey/options", null, Map.of()).andExpect(status().isOk()))
                .get("challenge")
                .asString();
    }

    private ResultActions signIn(SoftwarePasskey passkey, String challenge) throws Exception {
        passkey.counter++;
        return call("/api/v1/auth/passkey", null, Map.of("credential", passkey.sign(challenge, userHandle)));
    }

    private ResultActions remove(UUID id, String token) throws Exception {
        return mockMvc.perform(
                delete("/api/v1/me/passkeys/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static void rejected(ResultActions result) throws Exception {
        result.andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PASSKEY_REJECTED"));
    }

    private ResultActions call(String path, String token, Object body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
