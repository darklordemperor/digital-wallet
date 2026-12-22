package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.ledger.api.WalletFrozenException;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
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
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AdminIntegrationTest {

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
    void adminEndpointsShouldRequireAdminRole() throws Exception {
        Account user = register("plain");

        mockMvc.perform(get("/api/v1/admin/wallets")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/wallets").header(HttpHeaders.AUTHORIZATION, bearer(user.token())))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        changeStatus(user.token(), user.walletId(), "FROZEN", "nope").andExpect(status().isForbidden());
    }

    @Test
    void freezeShouldBlockMoneyMovementAndUnfreezeShouldRestoreIt() throws Exception {
        Account admin = registerAdmin();
        Account alice = register("frozen-alice");

        changeStatus(admin.token(), alice.walletId(), "FROZEN", "Suspicious \"chargeback\" pattern")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(alice.walletId().toString()))
                .andExpect(jsonPath("$.status").value("FROZEN"));

        assertThatThrownBy(() -> topupUseCase.execute(
                        alice.userId(), "frz-" + UUID.randomUUID(), new BigDecimal("10.00"), "req"))
                .isInstanceOf(WalletFrozenException.class);

        // Idempotent: freezing again writes no second audit row.
        changeStatus(admin.token(), alice.walletId(), "FROZEN", "again").andExpect(status().isOk());
        assertThat(countAudit(alice.walletId(), "WALLET_FROZEN")).isEqualTo(1);

        changeStatus(admin.token(), alice.walletId(), "ACTIVE", "Cleared after review")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        assertThat(countAudit(alice.walletId(), "WALLET_UNFROZEN")).isEqualTo(1);
        assertThat(topupUseCase
                        .execute(alice.userId(), "frz-" + UUID.randomUUID(), new BigDecimal("10.00"), "req")
                        .balanceAfter())
                .isEqualByComparingTo("10.00");

        // The audit view exposes metadata as a JSON object, with the reason intact.
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .param("action", "wallet_frozen")
                        .param("entityId", alice.walletId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].action").value("WALLET_FROZEN"))
                .andExpect(jsonPath("$.items[0].actorEmail").value(admin.email()))
                .andExpect(jsonPath("$.items[0].metadata.from").value("ACTIVE"))
                .andExpect(jsonPath("$.items[0].metadata.to").value("FROZEN"))
                .andExpect(jsonPath("$.items[0].metadata.reason").value("Suspicious \"chargeback\" pattern"));
    }

    @Test
    void walletListShouldFilterByEmailSubstringAndStatus() throws Exception {
        Account admin = registerAdmin();
        String marker = "find_me-" + UUID.randomUUID().toString().substring(0, 8);
        Account target = register(marker);

        mockMvc.perform(get("/api/v1/admin/wallets")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .param("email", marker.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(
                        jsonPath("$.items[0].walletId").value(target.walletId().toString()))
                .andExpect(jsonPath("$.items[0].role").value("USER"))
                .andExpect(jsonPath("$.items[0].status").value("ACTIVE"));

        // "_" is matched literally, not as a LIKE wildcard.
        mockMvc.perform(get("/api/v1/admin/wallets")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .param("email", marker.replace('_', 'x')))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/admin/wallets")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .param("email", marker)
                        .param("status", "FROZEN"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void changeStatusShouldValidateInput() throws Exception {
        Account admin = registerAdmin();
        Account bob = register("validate-bob");

        changeStatus(admin.token(), bob.walletId(), "CLOSED", "x").andExpect(status().isBadRequest());
        changeStatus(admin.token(), bob.walletId(), "FROZEN", " ").andExpect(status().isBadRequest());
        changeStatus(admin.token(), UUID.randomUUID(), "FROZEN", "missing")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WALLET_NOT_FOUND"));
    }

    private ResultActions changeStatus(String token, UUID walletId, String newStatus, String reason) throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of("status", newStatus, "reason", reason));
        return mockMvc.perform(patch("/api/v1/admin/wallets/{id}/status", walletId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private Account registerAdmin() throws Exception {
        Account account = register("admin");
        jdbcClient
                .sql("UPDATE identity.users SET role = 'ADMIN' WHERE id = :id")
                .param("id", account.userId())
                .update();
        // Role is a JWT claim, so log in again to get an ADMIN token.
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(account.email(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();
        String token = objectMapper
                .readTree(login.getResponse().getContentAsString())
                .get("accessToken")
                .asText();
        return new Account(account.userId(), account.walletId(), account.email(), token);
    }

    private Account register(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\", \"fullName\": \"Test %s\"}"
                                .formatted(email, PASSWORD, prefix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Account(
                UUID.fromString(json.get("user").get("id").asText()),
                UUID.fromString(json.get("walletId").asText()),
                email,
                json.get("accessToken").asText());
    }

    private long countAudit(UUID walletId, String action) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE entity_id = :id AND action = :action")
                .param("id", walletId)
                .param("action", action)
                .query(Long.class)
                .single();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private record Account(UUID userId, UUID walletId, String email, String token) {}
}
