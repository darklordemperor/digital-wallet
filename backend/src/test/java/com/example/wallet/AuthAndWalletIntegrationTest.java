package com.example.wallet;

import static com.example.wallet.AuthTestCookies.refreshToken;
import static com.example.wallet.AuthTestCookies.withRefreshToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthAndWalletIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void registerShouldCreateUserWalletAndAuditLogAndRejectDuplicateEmail() throws Exception {
        String email = "alice-" + UUID.randomUUID() + "@example.com";
        String body = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "fullName": "Alice Smith"
                }
                """.formatted(email);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.walletId").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String accessToken = json.get("accessToken").asText();
        UUID userId = UUID.fromString(json.get("user").get("id").asText());

        Integer auditCount = jdbcClient
                .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE actor_user_id = :userId"
                        + " AND action = 'USER_REGISTERED'")
                .param("userId", userId)
                .query(Integer.class)
                .single();
        assertThat(auditCount).isEqualTo(1);

        // Fetch /api/v1/wallets/me with issued JWT
        mockMvc.perform(get("/api/v1/wallets/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.currency").value("THB"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Duplicate email (case-insensitive) should return 409 ProblemDetail
        String duplicateBody = """
                {
                  "email": "%s",
                  "password": "AnotherPassword123!",
                  "fullName": "Alice Duplicate"
                }
                """.formatted(email.toUpperCase());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void loginAndRefreshTokenRotationShouldWorkAndRejectInvalidCredentialsOrReusedToken() throws Exception {
        String email = "bob-" + UUID.randomUUID() + "@example.com";
        String registerBody = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "fullName": "Bob Jones"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated());

        // Wrong password -> 401 ProblemDetail
        String badLoginBody = """
                {
                  "email": "%s",
                  "password": "WrongPassword123!"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLoginBody))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // Valid login -> 200
        String validLoginBody = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!"
                }
                """.formatted(email);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLoginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        String firstRefreshToken = refreshToken(loginResult.getResponse());

        // Refresh rotates token -> 200
        MvcResult refreshResult = mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), firstRefreshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();
        assertThat(refreshToken(refreshResult.getResponse())).isNotEqualTo(firstRefreshToken);

        // Reusing a refresh token rotated a while ago -> 401 ProblemDetail
        jdbcClient
                .sql("UPDATE identity.refresh_tokens SET revoked_at = revoked_at - INTERVAL '1 minute'"
                        + " WHERE revoked_at IS NOT NULL AND user_id ="
                        + " (SELECT id FROM identity.users WHERE email = :email)")
                .param("email", email)
                .update();
        mockMvc.perform(withRefreshToken(post("/api/v1/auth/refresh"), firstRefreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void otherServicesShouldGetThePublicKeyOnly() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys.length()").value(1))
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].n").isNotEmpty())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void walletMeWithoutTokenShouldReturnUnauthorizedProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/wallets/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void registerWithInvalidPayloadShouldReturnValidationProblemDetail() throws Exception {
        String invalidBody = """
                {
                  "email": "not-an-email",
                  "password": "short",
                  "fullName": ""
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.email").isNotEmpty())
                .andExpect(jsonPath("$.errors.password").isNotEmpty())
                .andExpect(jsonPath("$.errors.fullName").isNotEmpty());
    }
}
