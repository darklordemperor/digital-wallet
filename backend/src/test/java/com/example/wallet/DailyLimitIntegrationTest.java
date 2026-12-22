package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import com.example.wallet.transfer.domain.exception.DailyTransferLimitExceededException;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DailyLimitIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private TransferUseCase transferUseCase;

    @Test
    void transfersBeyondTheWalletDailyLimitShouldBeRejected() throws Exception {
        Account alice = register("limit-alice");
        Account bob = register("limit-bob");
        topupUseCase.execute(alice.userId(), "top-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req");
        setLimitDirectly(alice.walletId(), new BigDecimal("300.00"));

        transferUseCase.execute(
                alice.userId(), "t1-" + UUID.randomUUID(), bob.email(), new BigDecimal("200.00"), null, "req");

        assertThatThrownBy(() -> transferUseCase.execute(
                        alice.userId(), "t2-" + UUID.randomUUID(), bob.email(), new BigDecimal("100.01"), null, "req"))
                .isInstanceOf(DailyTransferLimitExceededException.class)
                .hasMessageContaining("remaining today: 100.00");

        // Exactly the remaining budget is still allowed.
        transferUseCase.execute(
                alice.userId(), "t3-" + UUID.randomUUID(), bob.email(), new BigDecimal("100.00"), null, "req");

        mockMvc.perform(get("/api/v1/wallets/me/daily-limit").header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(300.00))
                .andExpect(jsonPath("$.customLimit").value(true))
                .andExpect(jsonPath("$.usedToday").value(300.00))
                .andExpect(jsonPath("$.remainingToday").value(0.00))
                .andExpect(jsonPath("$.resetsAt").exists());
    }

    @Test
    void overLimitTransferOverHttpShouldReturn422() throws Exception {
        Account alice = register("limit-http-alice");
        Account bob = register("limit-http-bob");
        topupUseCase.execute(alice.userId(), "top-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req");
        setLimitDirectly(alice.walletId(), new BigDecimal("50.00"));

        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .header("Idempotency-Key", "http-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\":\"%s\",\"amount\":60.00}".formatted(bob.email())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("DAILY_LIMIT_EXCEEDED"));
    }

    @Test
    void adminShouldSetAndClearWalletLimitWithAudit() throws Exception {
        Account admin = registerAdmin();
        Account carol = register("limit-carol");

        mockMvc.perform(put("/api/v1/admin/wallets/{id}/daily-limit", carol.walletId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyLimit\":1234.50,\"reason\":\"KYC level 1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(1234.50))
                .andExpect(jsonPath("$.customLimit").value(true));

        mockMvc.perform(put("/api/v1/admin/wallets/{id}/daily-limit", carol.walletId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyLimit\":null,\"reason\":\"Back to default\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(50000.00))
                .andExpect(jsonPath("$.customLimit").value(false));

        mockMvc.perform(put("/api/v1/admin/wallets/{id}/daily-limit", carol.walletId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyLimit\":0,\"reason\":\"bad\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/admin/wallets/{id}/daily-limit", carol.walletId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(carol.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dailyLimit\":10,\"reason\":\"self-service\"}"))
                .andExpect(status().isForbidden());

        assertThat(jdbcClient
                        .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE entity_id = :id AND action = :action")
                        .param("id", carol.walletId())
                        .param("action", "WALLET_DAILY_LIMIT_CHANGED")
                        .query(Long.class)
                        .single())
                .isEqualTo(2);
    }

    private void setLimitDirectly(UUID walletId, BigDecimal limit) {
        jdbcClient
                .sql("UPDATE ledger.wallets SET daily_transfer_limit = :limit WHERE id = :id")
                .param("limit", limit)
                .param("id", walletId)
                .update();
    }

    private Account registerAdmin() throws Exception {
        Account account = register("limit-admin");
        jdbcClient
                .sql("UPDATE identity.users SET role = 'ADMIN' WHERE id = :id")
                .param("id", account.userId())
                .update();
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(account.email(), PASSWORD)))
                .andExpect(status().isOk())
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
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Account(
                UUID.fromString(json.get("user").get("id").asText()),
                UUID.fromString(json.get("walletId").asText()),
                email,
                json.get("accessToken").asText());
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private record Account(UUID userId, UUID walletId, String email, String token) {}
}
