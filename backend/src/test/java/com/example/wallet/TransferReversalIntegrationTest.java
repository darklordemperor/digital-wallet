package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.ledger.application.usecase.ReconcileLedgerUseCase;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.api.TransferResult;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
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
class TransferReversalIntegrationTest {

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

    @Autowired
    private ReconcileLedgerUseCase reconcileLedgerUseCase;

    @Test
    void reversalShouldMoveMoneyBackWithCompensatingEntriesOnce() throws Exception {
        Account admin = registerAdmin();
        Account alice = register("rev-alice");
        Account bob = register("rev-bob");
        topupUseCase.execute(alice.userId(), "top-" + UUID.randomUUID(), new BigDecimal("500.00"), "req");
        TransferResult transfer = transferUseCase.execute(
                alice.userId(), "tx-" + UUID.randomUUID(), bob.email(), new BigDecimal("200.00"), null, "req");
        String key = "rev-" + UUID.randomUUID();

        reverse(admin, transfer.transferId(), key, "Customer reported fraud")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transferId").value(transfer.transferId().toString()))
                .andExpect(jsonPath("$.amount").value(200.00));

        assertThat(balance(alice.walletId())).isEqualByComparingTo("500.00");
        assertThat(balance(bob.walletId())).isEqualByComparingTo("0.00");
        assertThat(jdbcClient
                        .sql("SELECT status FROM transfer.transfers WHERE id = :id")
                        .param("id", transfer.transferId())
                        .query(String.class)
                        .single())
                .isEqualTo("REVERSED");
        // Original rows stay; two compensating rows were added.
        assertThat(jdbcClient
                        .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE reference_id = :id")
                        .param("id", transfer.transferId())
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
        assertThat(jdbcClient
                        .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE reference_type = 'REVERSAL'"
                                + " AND wallet_id IN (:a, :b)")
                        .param("a", alice.walletId())
                        .param("b", bob.walletId())
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
        assertThat(reconcileLedgerUseCase.run().mismatches())
                .noneMatch(m ->
                        m.walletId().equals(alice.walletId()) || m.walletId().equals(bob.walletId()));

        // Same key replays the same reversal; a new key is rejected as a second reversal.
        reverse(admin, transfer.transferId(), key, "Customer reported fraud").andExpect(status().isCreated());
        reverse(admin, transfer.transferId(), key, "Different reason")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
        reverse(admin, transfer.transferId(), "rev-" + UUID.randomUUID(), "Again")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRANSFER_ALREADY_REVERSED"));
        assertThat(balance(alice.walletId())).isEqualByComparingTo("500.00");

        // Both sides get a notification and see the reversal in their history.
        assertThat(jdbcClient
                        .sql("SELECT aggregate_id FROM shared.outbox_events WHERE event_type ="
                                + " 'wallet.notification.requested' AND payload ->> 'title' = 'Transfer reversed'"
                                + " AND aggregate_id IN (:users)")
                        .param("users", java.util.List.of(alice.userId(), bob.userId()))
                        .query(UUID.class)
                        .list())
                .containsExactlyInAnyOrder(alice.userId(), bob.userId());
        mockMvc.perform(get("/api/v1/transactions")
                        .param("type", "REVERSAL_OUT")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
        assertThat(jdbcClient
                        .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE entity_id = :id"
                                + " AND action = 'TRANSFER_REVERSED'")
                        .param("id", transfer.transferId())
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
    }

    @Test
    void reversalShouldFailWhenRecipientAlreadySpentTheMoney() throws Exception {
        Account admin = registerAdmin();
        Account alice = register("rev2-alice");
        Account bob = register("rev2-bob");
        Account carol = register("rev2-carol");
        topupUseCase.execute(alice.userId(), "top-" + UUID.randomUUID(), new BigDecimal("100.00"), "req");
        TransferResult transfer = transferUseCase.execute(
                alice.userId(), "tx-" + UUID.randomUUID(), bob.email(), new BigDecimal("100.00"), null, "req");
        transferUseCase.execute(
                bob.userId(), "tx-" + UUID.randomUUID(), carol.email(), new BigDecimal("60.00"), null, "req");

        reverse(admin, transfer.transferId(), "rev-" + UUID.randomUUID(), "Too late")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("REVERSAL_INSUFFICIENT_BALANCE"));
        assertThat(balance(bob.walletId())).isEqualByComparingTo("40.00");
    }

    @Test
    void reversalRequiresAdminAndKnownTransfer() throws Exception {
        Account admin = registerAdmin();
        Account user = register("rev-user");
        reverse(user, UUID.randomUUID(), "k-" + UUID.randomUUID(), "nope").andExpect(status().isForbidden());
        reverse(admin, UUID.randomUUID(), "k-" + UUID.randomUUID(), "missing")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRANSFER_NOT_FOUND"));
    }

    @Test
    void reversedTransferShouldNoLongerCountTowardsTheDailyLimit() throws Exception {
        Account admin = registerAdmin();
        Account alice = register("rev3-alice");
        Account bob = register("rev3-bob");
        topupUseCase.execute(alice.userId(), "top-" + UUID.randomUUID(), new BigDecimal("300.00"), "req");
        TransferResult transfer = transferUseCase.execute(
                alice.userId(), "tx-" + UUID.randomUUID(), bob.email(), new BigDecimal("120.00"), null, "req");
        reverse(admin, transfer.transferId(), "rev-" + UUID.randomUUID(), "Refund")
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/wallets/me/daily-limit").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(jsonPath("$.usedToday").value(0.00));
    }

    private ResultActions reverse(Account actor, UUID transferId, String key, String reason) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/transfers/{id}/reversal", transferId)
                .header(HttpHeaders.AUTHORIZATION, bearer(actor))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("reason", reason))));
    }

    private BigDecimal balance(UUID walletId) {
        return jdbcClient
                .sql("SELECT balance FROM ledger.wallets WHERE id = :id")
                .param("id", walletId)
                .query(BigDecimal.class)
                .single();
    }

    private Account registerAdmin() throws Exception {
        Account account = register("rev-admin");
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

    private static String bearer(Account account) {
        return "Bearer " + account.token();
    }

    private record Account(UUID userId, UUID walletId, String email, String token) {}
}
