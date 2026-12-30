package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.ledger.api.InsufficientBalanceException;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.api.TransferResult;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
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
class TransferIntegrationTest {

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
    void transferShouldMoveMoneyWriteLedgerAuditAndOutboxAndHandleIdempotency() throws Exception {
        RegisteredUser alice = registerUser("alice");
        RegisteredUser bob = registerUser("bob");
        topupUseCase.execute(alice.userId(), "seed-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req-seed");

        String idempotencyKey = "tx-" + UUID.randomUUID();
        String payload = """
                {
                  "recipientEmail": "%s",
                  "amount": 250.50,
                  "note": "Lunch split"
                }
                """.formatted(bob.email());

        MvcResult first = mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transferId").isNotEmpty())
                .andExpect(jsonPath("$.fromWalletId").value(alice.walletId().toString()))
                .andExpect(jsonPath("$.toWalletId").value(bob.walletId().toString()))
                .andExpect(jsonPath("$.recipientEmail").value(bob.email()))
                .andExpect(jsonPath("$.amount").value(250.50))
                .andExpect(jsonPath("$.balanceAfter").value(749.50))
                .andExpect(jsonPath("$.note").value("Lunch split"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();

        UUID transferId = UUID.fromString(objectMapper
                .readTree(first.getResponse().getContentAsString())
                .get("transferId")
                .asText());

        // Duplicate request with same key and same logical payload replays original response
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transferId").value(transferId.toString()))
                .andExpect(jsonPath("$.balanceAfter").value(749.50));

        // Same key with different payload -> 409 Conflict ProblemDetail
        String conflictingPayload = """
                {
                  "recipientEmail": "%s",
                  "amount": 300.00,
                  "note": "Lunch split"
                }
                """.formatted(bob.email());

        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conflictingPayload))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

        assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("749.50");
        assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("250.50");

        // Verify 2 ledger entries (TRANSFER_OUT + TRANSFER_IN), 1 audit log, 1 unpublished outbox event
        Integer ledgerCount = jdbcClient
                .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE reference_type = 'TRANSFER'"
                        + " AND reference_id = :id")
                .param("id", transferId)
                .query(Integer.class)
                .single();
        assertThat(ledgerCount).isEqualTo(2);

        Integer auditCount = jdbcClient
                .sql("SELECT COUNT(*) FROM audit.audit_logs WHERE action = 'TRANSFER_COMPLETED' AND entity_id = :id")
                .param("id", transferId)
                .query(Integer.class)
                .single();
        assertThat(auditCount).isEqualTo(1);

        Integer outboxCount =
                jdbcClient.sql("""
                        SELECT COUNT(*) FROM shared.outbox_events
                        WHERE aggregate_id = :id
                          AND event_type = 'wallet.transfer.completed'
                        """).param("id", transferId).query(Integer.class).single();
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void senderNameWithControlCharactersIsEscapedInTheOutboxEvent() throws Exception {
        RegisteredUser alice = registerUser("alice-newline", "Alice\\n\\t\\\"Al\\\" Smith");
        RegisteredUser bob = registerUser("bob-newline");
        topupUseCase.execute(alice.userId(), "seed-" + UUID.randomUUID(), new BigDecimal("100.00"), "req-seed");

        TransferResult result = transferUseCase.execute(
                alice.userId(), "tx-" + UUID.randomUUID(), bob.email(), new BigDecimal("10.00"), null, "req-newline");

        String senderName = jdbcClient
                .sql("SELECT payload ->> 'senderName' FROM shared.outbox_events WHERE aggregate_id = :id")
                .param("id", result.transferId())
                .query(String.class)
                .single();
        assertThat(senderName).isEqualTo("Alice\n\t\"Al\" Smith");
    }

    @Test
    void transferShouldRejectSelfTransferMissingRecipientAndInsufficientBalance() throws Exception {
        RegisteredUser alice = registerUser("alice-err");
        RegisteredUser bob = registerUser("bob-err");
        topupUseCase.execute(alice.userId(), "seed-" + UUID.randomUUID(), new BigDecimal("50.00"), "req-seed");

        // Self-transfer -> 422
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .header("Idempotency-Key", "self-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\": \"" + alice.email() + "\", \"amount\": 10.00}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER_NOT_ALLOWED"));

        // Non-existent recipient -> 404
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .header("Idempotency-Key", "missing-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\": \"nobody@example.com\", \"amount\": 10.00}"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("RECIPIENT_NOT_FOUND"));

        // Insufficient balance -> 422
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .header("Idempotency-Key", "overdraft-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientEmail\": \"" + bob.email() + "\", \"amount\": 100.00}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));
    }

    @Test
    void concurrentTransfersFromSameWalletShouldPreventOverdraft() throws Exception {
        RegisteredUser alice = registerUser("alice-race");
        RegisteredUser bob = registerUser("bob-race");
        topupUseCase.execute(alice.userId(), "seed-" + UUID.randomUUID(), new BigDecimal("500.00"), "req-seed");

        int totalRequests = 10;
        CountDownLatch ready = new CountDownLatch(totalRequests);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(totalRequests);

        List<Future<TransferResult>> futures = new ArrayList<>();
        int succeeded = 0;
        int insufficientCount = 0;
        try {
            for (int i = 0; i < totalRequests; i++) {
                String key = "race-" + i + "-" + UUID.randomUUID();
                futures.add(executor.submit(
                        transferTask(ready, start, alice.userId(), key, bob.email(), new BigDecimal("100.00"))));
            }
            ready.await();
            start.countDown();

            for (Future<TransferResult> future : futures) {
                try {
                    future.get();
                    succeeded++;
                } catch (ExecutionException ex) {
                    if (ex.getCause() instanceof InsufficientBalanceException) {
                        insufficientCount++;
                    } else {
                        throw ex;
                    }
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(succeeded).isEqualTo(5);
        assertThat(insufficientCount).isEqualTo(5);
        assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("0.00");
        assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("500.00");
    }

    @Test
    void concurrentOppositeDirectionTransfersShouldNotDeadlockAndConserveMoney() throws Exception {
        RegisteredUser alice = registerUser("alice-bi");
        RegisteredUser bob = registerUser("bob-bi");
        topupUseCase.execute(alice.userId(), "seed-a-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req-seed");
        topupUseCase.execute(bob.userId(), "seed-b-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req-seed");

        int perDirection = 5;
        int totalTasks = perDirection * 2;
        CountDownLatch ready = new CountDownLatch(totalTasks);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(totalTasks);

        List<Future<TransferResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < perDirection; i++) {
                futures.add(executor.submit(transferTask(
                        ready,
                        start,
                        alice.userId(),
                        "a2b-" + i + "-" + UUID.randomUUID(),
                        bob.email(),
                        new BigDecimal("50.00"))));
                futures.add(executor.submit(transferTask(
                        ready,
                        start,
                        bob.userId(),
                        "b2a-" + i + "-" + UUID.randomUUID(),
                        alice.email(),
                        new BigDecimal("30.00"))));
            }
            ready.await();
            start.countDown();

            for (Future<TransferResult> future : futures) {
                assertThat(future.get().status()).isEqualTo("COMPLETED");
            }
        } finally {
            executor.shutdownNow();
        }

        // Alice: 1000 - (5 * 50) + (5 * 30) = 900.00; Bob: 1000 + 250 - 150 = 1100.00
        BigDecimal aliceFinal = walletBalance(alice.walletId());
        BigDecimal bobFinal = walletBalance(bob.walletId());
        assertThat(aliceFinal).isEqualByComparingTo("900.00");
        assertThat(bobFinal).isEqualByComparingTo("1100.00");
        assertThat(aliceFinal.add(bobFinal)).isEqualByComparingTo("2000.00");
    }

    @Test
    void concurrentDuplicateTransferRequestsShouldExecuteOnce() throws Exception {
        RegisteredUser alice = registerUser("alice-dup");
        RegisteredUser bob = registerUser("bob-dup");
        topupUseCase.execute(alice.userId(), "seed-" + UUID.randomUUID(), new BigDecimal("500.00"), "req-seed");

        int attempts = 5;
        String sharedKey = "dup-tx-" + UUID.randomUUID();
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(attempts);

        List<Future<TransferResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                futures.add(executor.submit(
                        transferTask(ready, start, alice.userId(), sharedKey, bob.email(), new BigDecimal("200.00"))));
            }
            ready.await();
            start.countDown();

            List<UUID> transferIds = new ArrayList<>();
            for (Future<TransferResult> future : futures) {
                transferIds.add(future.get().transferId());
            }
            assertThat(transferIds).hasSize(attempts);
            assertThat(transferIds).containsOnly(transferIds.getFirst());
        } finally {
            executor.shutdownNow();
        }

        assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("300.00");
        assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("200.00");
    }

    private Callable<TransferResult> transferTask(
            CountDownLatch ready,
            CountDownLatch start,
            UUID senderUserId,
            String key,
            String recipientEmail,
            BigDecimal amount) {
        return () -> {
            ready.countDown();
            start.await();
            return transferUseCase.execute(senderUserId, key, recipientEmail, amount, null, "req-concurrent");
        };
    }

    private BigDecimal walletBalance(UUID walletId) {
        return jdbcClient
                .sql("SELECT balance FROM ledger.wallets WHERE id = :id")
                .param("id", walletId)
                .query(BigDecimal.class)
                .single();
    }

    private RegisteredUser registerUser(String prefix) throws Exception {
        return registerUser(prefix, prefix + " User");
    }

    /** @param fullNameJson the name as it is written inside a JSON string */
    private RegisteredUser registerUser(String prefix, String fullNameJson) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        String body = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "fullName": "%s"
                }
                """.formatted(email, fullNameJson);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new RegisteredUser(
                UUID.fromString(json.get("user").get("id").asText()),
                email,
                UUID.fromString(json.get("walletId").asText()),
                json.get("accessToken").asText());
    }

    private record RegisteredUser(UUID userId, String email, UUID walletId, String accessToken) {}
}
