package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.scheduling.application.usecase.RunDueScheduledTransfersUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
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
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ScheduledTransferIntegrationTest {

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
    private RunDueScheduledTransfersUseCase runDue;

    @Test
    void createShouldValidateAndListShouldReturnOwnSchedules() throws Exception {
        Account alice = register("sch-alice");
        Account bob = register("sch-bob");
        Instant inOneHour = Instant.now().plus(1, ChronoUnit.HOURS);

        create(alice, bob.email(), "25.00", "MONTHLY", inOneHour)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.frequency").value("MONTHLY"))
                .andExpect(jsonPath("$.amount").value(25.00))
                .andExpect(jsonPath("$.runCount").value(0));

        create(alice, alice.email(), "1.00", "ONCE", inOneHour)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER_NOT_ALLOWED"));
        create(alice, "nobody-" + UUID.randomUUID() + "@example.com", "1.00", "ONCE", inOneHour)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPIENT_NOT_FOUND"));
        create(alice, bob.email(), "1.00", "ONCE", Instant.now().minus(1, ChronoUnit.HOURS))
                .andExpect(status().isBadRequest());
        create(alice, bob.email(), "1.00", "HOURLY", inOneHour).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/scheduled-transfers").header(HttpHeaders.AUTHORIZATION, alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].recipientEmail").value(bob.email()));
        mockMvc.perform(get("/api/v1/scheduled-transfers").header(HttpHeaders.AUTHORIZATION, bob.bearer()))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void dueOneTimeScheduleShouldTransferOnceAndComplete() throws Exception {
        Account alice = register("sch-once-a");
        Account bob = register("sch-once-b");
        topup(alice, "100.00");
        UUID id = createId(alice, bob.email(), "30.00", "ONCE");
        makeDue(id);

        runDue.runDue();
        runDue.runDue(); // second tick must not run it again

        assertThat(balance(alice)).isEqualByComparingTo("70.00");
        assertThat(balance(bob)).isEqualByComparingTo("30.00");
        assertThat(column(id, "status")).isEqualTo("COMPLETED");
        assertThat(column(id, "run_count")).isEqualTo("1");
        assertThat(column(id, "next_run_at")).isNull();
    }

    @Test
    void rejectedRecurringRunShouldRecordErrorAndMoveToNextOccurrence() throws Exception {
        Account alice = register("sch-fail-a");
        Account bob = register("sch-fail-b");
        UUID id = createId(alice, bob.email(), "50.00", "DAILY"); // alice has 0.00
        makeDue(id);

        runDue.runDue();

        assertThat(balance(alice)).isEqualByComparingTo("0.00");
        assertThat(column(id, "status")).isEqualTo("ACTIVE");
        assertThat(column(id, "last_error_code")).isEqualTo("INSUFFICIENT_BALANCE");
        assertThat(column(id, "run_count")).isEqualTo("0");
        assertThat(nextRunAt(id)).isAfter(Instant.now());
        assertThat(count(
                        "SELECT COUNT(*) FROM audit.audit_logs WHERE entity_id = :id AND action = :a",
                        id,
                        "SCHEDULED_TRANSFER_FAILED"))
                .isEqualTo(1);
    }

    @Test
    void rerunAfterAnAlreadyCommittedTransferShouldNotDebitTwice() throws Exception {
        Account alice = register("sch-idem-a");
        Account bob = register("sch-idem-b");
        topup(alice, "100.00");
        UUID id = createId(alice, bob.email(), "40.00", "ONCE");
        Instant occurrence = makeDue(id);

        // Simulate a worker that committed this occurrence's transfer but never advanced the schedule.
        transferUseCase.execute(
                alice.userId(),
                "sched-" + id + "-" + occurrence.getEpochSecond(),
                bob.email(),
                new BigDecimal("40.00"),
                "Rent", // same payload as the schedule, so this is a replay, not an idempotency conflict
                "req");

        runDue.runDue();

        assertThat(balance(alice)).isEqualByComparingTo("60.00");
        assertThat(column(id, "status")).isEqualTo("COMPLETED");
    }

    @Test
    void parallelWorkersShouldRunADueOccurrenceExactlyOnce() throws Exception {
        Account alice = register("sch-par-a");
        Account bob = register("sch-par-b");
        topup(alice, "100.00");
        UUID id = createId(alice, bob.email(), "10.00", "ONCE");
        makeDue(id);

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Callable<RunDueScheduledTransfersUseCase.RunSummary>> workers = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                workers.add(runDue::runDue);
            }
            int succeeded = 0;
            for (Future<RunDueScheduledTransfersUseCase.RunSummary> f : pool.invokeAll(workers)) {
                succeeded += f.get().succeeded();
            }
            assertThat(succeeded).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(balance(alice)).isEqualByComparingTo("90.00");
    }

    @Test
    void pauseResumeCancelShouldBeOwnerOnlyAndStateChecked() throws Exception {
        Account alice = register("sch-life-a");
        Account bob = register("sch-life-b");
        UUID id = createId(alice, bob.email(), "5.00", "WEEKLY");

        action(bob, post("/api/v1/scheduled-transfers/{id}/pause", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SCHEDULED_TRANSFER_NOT_FOUND"));

        action(alice, post("/api/v1/scheduled-transfers/{id}/pause", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));
        // A paused schedule is never picked up, even when its time has come.
        jdbcClient
                .sql("UPDATE scheduling.scheduled_transfers SET next_run_at = NOW() - INTERVAL '1 minute'"
                        + " WHERE id = :id")
                .param("id", id)
                .update();
        runDue.runDue();
        assertThat(column(id, "run_count")).isEqualTo("0");

        action(alice, post("/api/v1/scheduled-transfers/{id}/resume", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        assertThat(nextRunAt(id)).isAfter(Instant.now());

        action(alice, delete("/api/v1/scheduled-transfers/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.nextRunAt").isEmpty());
        action(alice, delete("/api/v1/scheduled-transfers/{id}", id)).andExpect(status().isOk());
        action(alice, post("/api/v1/scheduled-transfers/{id}/resume", id))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SCHEDULE_INVALID_STATE"));
    }

    // ---- helpers ----

    private ResultActions create(Account owner, String recipient, String amount, String frequency, Instant startAt)
            throws Exception {
        String body = """
                {"recipientEmail": "%s", "amount": %s, "frequency": "%s", "startAt": "%s", "note": "Rent"}
                """.formatted(recipient, amount, frequency, startAt);
        return mockMvc.perform(post("/api/v1/scheduled-transfers")
                .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private UUID createId(Account owner, String recipient, String amount, String frequency) throws Exception {
        MvcResult result = create(
                        owner, recipient, amount, frequency, Instant.now().plus(1, ChronoUnit.HOURS))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asText());
    }

    /** Moves the schedule's anchor one hour into the past so it is due now; returns the due occurrence. */
    private Instant makeDue(UUID id) {
        return jdbcClient
                .sql("""
                        UPDATE scheduling.scheduled_transfers
                        SET start_at = date_trunc('second', NOW()) - INTERVAL '1 hour',
                            next_run_at = date_trunc('second', NOW()) - INTERVAL '1 hour'
                        WHERE id = :id
                        RETURNING next_run_at
                        """)
                .param("id", id)
                .query(OffsetDateTime.class)
                .single()
                .toInstant();
    }

    private ResultActions action(
            Account who, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, who.bearer()));
    }

    private void topup(Account who, String amount) {
        topupUseCase.execute(who.userId(), "sch-top-" + UUID.randomUUID(), new BigDecimal(amount), "req");
    }

    private BigDecimal balance(Account who) {
        return jdbcClient
                .sql("SELECT balance FROM ledger.wallets WHERE user_id = :id")
                .param("id", who.userId())
                .query(BigDecimal.class)
                .single();
    }

    private String column(UUID id, String column) {
        return jdbcClient
                .sql("SELECT " + column + "::text FROM scheduling.scheduled_transfers WHERE id = :id")
                .param("id", id)
                .query(String.class)
                .optional()
                .orElse(null);
    }

    private Instant nextRunAt(UUID id) {
        return jdbcClient
                .sql("SELECT next_run_at FROM scheduling.scheduled_transfers WHERE id = :id")
                .param("id", id)
                .query(OffsetDateTime.class)
                .single()
                .toInstant();
    }

    private long count(String sql, UUID id, String action) {
        return jdbcClient
                .sql(sql)
                .param("id", id)
                .param("a", action)
                .query(Long.class)
                .single();
    }

    private Account register(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"StrongPassword123!\", \"fullName\": \"T\"}"
                                .formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Account(
                UUID.fromString(json.get("user").get("id").asText()),
                email,
                json.get("accessToken").asText());
    }

    private record Account(UUID userId, String email, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }
}
