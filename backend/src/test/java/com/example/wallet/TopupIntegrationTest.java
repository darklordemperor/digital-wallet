package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupResult;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
class TopupIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TopupUseCase topupUseCase;

    @Test
    void topupShouldCreditWalletWriteLedgerAndAuditLogAndHandleIdempotency() throws Exception {
        RegisteredUser user = registerUser();
        String idempotencyKey = "topup-" + UUID.randomUUID();

        // First top-up -> 201 Created
        MvcResult first = mockMvc.perform(post("/api/v1/topups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 1000.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.topupId").isNotEmpty())
                .andExpect(jsonPath("$.walletId").value(user.walletId().toString()))
                .andExpect(jsonPath("$.amount").value(1000.00))
                .andExpect(jsonPath("$.balanceAfter").value(1000.00))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();

        String firstTopupId = objectMapper
                .readTree(first.getResponse().getContentAsString())
                .get("topupId")
                .asText();

        // Duplicate request with same Idempotency-Key & same logical amount (1000 == 1000.00)
        mockMvc.perform(post("/api/v1/topups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 1000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.topupId").value(firstTopupId))
                .andExpect(jsonPath("$.balanceAfter").value(1000.00));

        // Same Idempotency-Key with different payload -> 409 Conflict ProblemDetail
        mockMvc.perform(post("/api/v1/topups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 500.00}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

        // Wallet balance must still be 1000.00
        mockMvc.perform(get("/api/v1/wallets/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1000.00));

        // Exactly 1 ledger entry and 1 TOPUP_COMPLETED audit log
        Integer ledgerCount = jdbcClient
                .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE wallet_id = :walletId AND entry_type = 'TOPUP'")
                .param("walletId", user.walletId())
                .query(Integer.class)
                .single();
        assertThat(ledgerCount).isEqualTo(1);

        Integer auditCount = jdbcClient
                .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE actor_user_id = :userId"
                        + " AND action = 'TOPUP_COMPLETED'")
                .param("userId", user.userId())
                .query(Integer.class)
                .single();
        assertThat(auditCount).isEqualTo(1);
    }

    @Test
    void topupShouldRejectMissingIdempotencyKeyAndInvalidAmount() throws Exception {
        RegisteredUser user = registerUser();

        mockMvc.perform(post("/api/v1/topups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 100.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("MISSING_HEADER"));

        mockMvc.perform(post("/api/v1/topups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .header("Idempotency-Key", "bad-amount-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void concurrentTopupsShouldNotLoseUpdatesAndDeduplicateSameIdempotencyKey() throws Exception {
        RegisteredUser user = registerUser();
        int uniqueCount = 5;
        String sharedDuplicateKey = "dup-concurrent-" + UUID.randomUUID();
        int duplicateAttempts = 3;
        int totalTasks = uniqueCount + duplicateAttempts;

        CountDownLatch ready = new CountDownLatch(totalTasks);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(totalTasks);

        List<Future<TopupResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < uniqueCount; i++) {
                String key = "unique-" + i + "-" + UUID.randomUUID();
                futures.add(executor.submit(topupTask(ready, start, user.userId(), key, new BigDecimal("100.00"))));
            }
            for (int i = 0; i < duplicateAttempts; i++) {
                futures.add(executor.submit(
                        topupTask(ready, start, user.userId(), sharedDuplicateKey, new BigDecimal("250.00"))));
            }

            ready.await();
            start.countDown();

            List<UUID> duplicateIds = new ArrayList<>();
            for (int i = 0; i < totalTasks; i++) {
                TopupResult res = futures.get(i).get();
                if (i >= uniqueCount) {
                    duplicateIds.add(res.topupId());
                }
            }
            // All 3 concurrent retries with the same key must return the exact same topupId
            assertThat(duplicateIds).hasSize(duplicateAttempts);
            assertThat(duplicateIds).containsOnly(duplicateIds.getFirst());
        } finally {
            executor.shutdownNow();
        }

        // Expected balance: 5 * 100.00 + 1 * 250.00 = 750.00
        BigDecimal finalBalance = jdbcClient
                .sql("SELECT balance FROM ledger.wallets WHERE id = :walletId")
                .param("walletId", user.walletId())
                .query(BigDecimal.class)
                .single();
        assertThat(finalBalance).isEqualByComparingTo("750.00");

        Integer ledgerCount = jdbcClient
                .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE wallet_id = :walletId AND entry_type = 'TOPUP'")
                .param("walletId", user.walletId())
                .query(Integer.class)
                .single();
        assertThat(ledgerCount).isEqualTo(uniqueCount + 1);
    }

    private Callable<TopupResult> topupTask(
            CountDownLatch ready, CountDownLatch start, UUID userId, String key, BigDecimal amount) {
        return () -> {
            ready.countDown();
            start.await();
            return topupUseCase.execute(userId, key, amount, "req-concurrent");
        };
    }

    private RegisteredUser registerUser() throws Exception {
        String email = "topup-" + UUID.randomUUID() + "@example.com";
        String body = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "fullName": "Topup Tester"
                }
                """.formatted(email);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new RegisteredUser(
                UUID.fromString(json.get("user").get("id").asText()),
                UUID.fromString(json.get("walletId").asText()),
                json.get("accessToken").asText());
    }

    private record RegisteredUser(UUID userId, UUID walletId, String accessToken) {}
}
