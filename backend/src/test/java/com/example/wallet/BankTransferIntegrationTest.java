package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.interbank.application.port.out.OtherBank;
import com.example.wallet.interbank.application.usecase.ReconcileOtherBankUseCase;
import com.example.wallet.interbank.application.usecase.ReconcileOtherBankUseCase.Difference;
import com.example.wallet.interbank.application.usecase.ReconcileOtherBankUseCase.Kind;
import com.example.wallet.interbank.application.usecase.ReconcileOtherBankUseCase.Report;
import com.example.wallet.interbank.application.usecase.SettleBankTransfersUseCase;
import com.example.wallet.ledger.api.LedgerReconciliation;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Against the real program that plays the other bank. The jobs are off, so that the tests decide when to ask it. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        properties = {
            "wallet.other-bank.enabled=false",
            "wallet.other-bank.timeout=PT1S",
            "wallet.other-bank.first-pause=PT0S",
            "wallet.transfer.otp-required=false"
        })
@AutoConfigureMockMvc
class BankTransferIntegrationTest {

    private static final String API_KEY = "test";

    private static final GenericContainer<?> OTHER_BANK = new GenericContainer<>("node:24-alpine")
            .withEnv("API_KEY", API_KEY)
            .withEnv("DATA_FILE", "/tmp/transfers.jsonl")
            .withCopyFileToContainer(MountableFile.forHostPath("../infra/other-bank/server.mjs"), "/server.mjs")
            .withCommand("node", "/server.mjs")
            .withExposedPorts(8070)
            .waitingFor(Wait.forHttp("/health"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TopupUseCase topups;

    @Autowired
    private SettleBankTransfersUseCase settle;

    @Autowired
    private ReconcileOtherBankUseCase reconcile;

    @Autowired
    private LedgerReconciliation ledger;

    @Autowired
    private OtherBank otherBank;

    private UUID userId;
    private String token;

    @DynamicPropertySource
    static void otherBank(DynamicPropertyRegistry registry) {
        OTHER_BANK.start();
        registry.add(
                "wallet.other-bank.url", () -> "http://" + OTHER_BANK.getHost() + ":" + OTHER_BANK.getMappedPort(8070));
        registry.add("wallet.other-bank.api-key", () -> API_KEY);
    }

    @AfterAll
    static void stopOtherBank() {
        OTHER_BANK.stop();
    }

    @BeforeEach
    void setUp() throws Exception {
        String email = "bank-" + UUID.randomUUID() + "@example.com";
        JsonNode user = json(mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"StrongPassword123!","fullName":"Bank Tester"}
                        """.formatted(email))));
        token = user.get("accessToken").asString();
        userId = jdbcClient
                .sql("SELECT id FROM identity.users WHERE email = :email")
                .param("email", email)
                .query(UUID.class)
                .single();
        topups.execute(userId, "top-" + UUID.randomUUID(), new BigDecimal("1000.00"), "test");
    }

    @Test
    void moneyLeavesTheWalletAtOnceAndTheOtherBankIsAskedLater() throws Exception {
        UUID id = send("1234567890", "100.00");

        assertThat(state(id)).isEqualTo("PENDING");
        assertThat(balance()).isEqualByComparingTo("900.00");

        settle.runDue();

        assertThat(state(id)).isEqualTo("COMPLETED");
        assertThat(balance()).isEqualByComparingTo("900.00");
        assertThat(ledger.run().invariants())
                .allSatisfy(check -> assertThat(check.violations()).isZero());
        mockMvc.perform(get("/api/v1/transactions").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.items[0].entryType").value("BANK_OUT"))
                .andExpect(jsonPath("$.items[0].counterpartyEmail").value("Other Bank xxx-x-x6789-x"));
        mockMvc.perform(get("/api/v1/wallets/me/daily-limit").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.usedToday").value(100.00));
    }

    @Test
    void refusedTransferGivesTheMoneyBackOnce() throws Exception {
        UUID id = send("1234560001", "100.00");

        settle.runDue();
        settle.runDue();

        assertThat(state(id)).isEqualTo("REFUNDED");
        assertThat(balance()).isEqualByComparingTo("1000.00");
        assertThat(entries(id)).containsExactly("BANK_OUT", "BANK_REFUND");
        assertThat(ledger.run().invariants())
                .allSatisfy(check -> assertThat(check.violations()).isZero());
        mockMvc.perform(get("/api/v1/bank-transfers/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.failureReason").value("Account closed"));
        mockMvc.perform(get("/api/v1/wallets/me/daily-limit").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.usedToday").value(0.00));
    }

    /** The bank has paid, but nobody hears of it. A refund now would give the money out twice. */
    @Test
    void lostAnswerIsNotAFailure() throws Exception {
        UUID cut = send("1234560003", "100.00");
        UUID slow = send("1234560002", "50.00");

        settle.runDue();

        assertThat(state(cut)).isEqualTo("PENDING");
        assertThat(state(slow)).isEqualTo("PENDING");
        assertThat(balance()).isEqualByComparingTo("850.00");

        settle.runDue();

        assertThat(state(cut)).isEqualTo("COMPLETED");
        assertThat(state(slow)).isEqualTo("COMPLETED");
        assertThat(paidThere(cut)).containsExactly(new BigDecimal("100.00"));
    }

    @Test
    void answerThatComesTwiceCountsOnce() throws Exception {
        UUID id = send("1234560004", "100.00");
        settle.runDue();
        assertThat(state(id)).isEqualTo("PENDING");
        jdbcClient
                .sql("UPDATE interbank.bank_transfers SET next_attempt_at = now() + INTERVAL '1 hour' WHERE id = :id")
                .param("id", id)
                .update();

        // Faked: the bank has not paid yet. That only makes the application ask again.
        changed(id);
        settle.runDue();
        assertThat(state(id)).isEqualTo("PENDING");

        Thread.sleep(3500);
        changed(id);
        changed(id);
        // Two instances at the same time.
        try (ExecutorService instances = Executors.newFixedThreadPool(2)) {
            instances.invokeAll(List.<Callable<Integer>>of(settle::runDue, settle::runDue));
        }
        changed(id);
        settle.runDue();

        assertThat(state(id)).isEqualTo("COMPLETED");
        assertThat(entries(id)).containsExactly("BANK_OUT");
        assertThat(jdbcClient
                        .sql("SELECT count(*) FROM audit.audit_logs WHERE entity_id = :id"
                                + " AND action = 'BANK_TRANSFER_COMPLETED'")
                        .param("id", id)
                        .query(Long.class)
                        .single())
                .isEqualTo(1);
    }

    @Test
    void undecidedTransferIsCancelledThereBeforeTheMoneyComesBack() throws Exception {
        UUID undecided = send("1234560005", "100.00");
        UUID paid = send("1234560003", "50.00");
        settle.runDue();
        assertThat(state(undecided)).isEqualTo("PENDING");

        makeOld(undecided);
        makeOld(paid);
        settle.runDue();

        assertThat(state(undecided)).isEqualTo("REFUNDED");
        // Too late to cancel: it answers that it has paid.
        assertThat(state(paid)).isEqualTo("COMPLETED");
        assertThat(balance()).isEqualByComparingTo("950.00");
        assertThat(paidThere(undecided)).isEmpty();
    }

    @Test
    void unreachableBankKeepsTheTransferOpenHoweverLongItTakes() throws Exception {
        UUID id = send("1234567890", "100.00");
        makeOld(id);
        OTHER_BANK
                .getDockerClient()
                .pauseContainerCmd(OTHER_BANK.getContainerId())
                .exec();
        try {
            settle.runDue();
            settle.runDue();
            assertThat(state(id)).isEqualTo("PENDING");
            assertThat(balance()).isEqualByComparingTo("900.00");
        } finally {
            OTHER_BANK
                    .getDockerClient()
                    .unpauseContainerCmd(OTHER_BANK.getContainerId())
                    .exec();
        }

        settle.runDue();

        assertThat(state(id)).isEqualTo("REFUNDED");
        assertThat(balance()).isEqualByComparingTo("1000.00");
    }

    @Test
    void comparisonFindsWhatDiffersBetweenTheTwoSides() throws Exception {
        UUID wrongAmount = send("1234560006", "100.00");
        UUID fine = send("1234567890", "10.00");
        UUID lostThere = send("1234567890", "20.00");
        jdbcClient
                .sql("UPDATE interbank.bank_transfers SET status = 'COMPLETED', finished_at = now() WHERE id = :id")
                .param("id", lostThere)
                .update();
        settle.runDue();
        UUID returnedHere = send("1234567890", "30.00");
        settle.runDue();
        jdbcClient
                .sql("UPDATE interbank.bank_transfers SET status = 'REFUNDED' WHERE id = :id")
                .param("id", returnedHere)
                .update();
        try {
            Report report = reconcile.run(
                    Instant.now().minus(Duration.ofHours(1)), Instant.now().plus(Duration.ofMinutes(1)));

            assertThat(report.differences())
                    .filteredOn(difference ->
                            List.of(wrongAmount, fine, lostThere, returnedHere).contains(difference.id()))
                    .extracting(Difference::kind, Difference::id)
                    .containsExactlyInAnyOrder(
                            tuple(Kind.AMOUNT_DIFFERS, wrongAmount),
                            tuple(Kind.MISSING_THERE, lostThere),
                            tuple(Kind.NOT_COMPLETED_HERE, returnedHere));
        } finally {
            // Other tests check the ledger, which has no refund for this one.
            jdbcClient
                    .sql("UPDATE interbank.bank_transfers SET status = 'COMPLETED' WHERE id = :id")
                    .param("id", returnedHere)
                    .update();
        }
    }

    @Test
    void sameKeyOrdersOnceAndRefusalsChangeNothing() throws Exception {
        String key = UUID.randomUUID().toString();
        JsonNode first = json(create(key, "1234567890", "100.00").andExpect(status().isAccepted()));
        JsonNode second = json(create(key, "1234567890", "100.00").andExpect(status().isAccepted()));
        assertThat(second.get("id")).isEqualTo(first.get("id"));
        create(key, "1234567890", "100.01").andExpect(status().isConflict());
        create(UUID.randomUUID().toString(), "1234567890", "900.01")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));
        create(UUID.randomUUID().toString(), "12345", "1.00").andExpect(status().isBadRequest());
        assertThat(balance()).isEqualByComparingTo("900.00");
        settle.runDue();
    }

    @Test
    void accountNumberIsNotReadableInTheDatabase() throws Exception {
        UUID id = send("1234567890", "1.00");
        assertThat(jdbcClient
                        .sql("SELECT account_number FROM interbank.bank_transfers WHERE id = :id")
                        .param("id", id)
                        .query(String.class)
                        .single())
                .doesNotContain("1234567890");
        settle.runDue();
    }

    private UUID send(String account, String amount) throws Exception {
        return UUID.fromString(
                json(create(UUID.randomUUID().toString(), account, amount).andExpect(status().isAccepted()))
                        .get("id")
                        .asString());
    }

    private ResultActions create(String key, String account, String amount) throws Exception {
        return mockMvc.perform(post("/api/v1/bank-transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"accountNumber":"%s","amount":%s}
                        """.formatted(account, amount)));
    }

    private void changed(UUID id) throws Exception {
        mockMvc.perform(post("/api/v1/webhooks/bank-transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"" + id + "\"}"))
                .andExpect(status().isNoContent());
    }

    private void makeOld(UUID id) {
        jdbcClient
                .sql("UPDATE interbank.bank_transfers SET created_at = created_at - INTERVAL '11 minutes'"
                        + " WHERE id = :id")
                .param("id", id)
                .update();
    }

    private String state(UUID id) {
        return jdbcClient
                .sql("SELECT status FROM interbank.bank_transfers WHERE id = :id")
                .param("id", id)
                .query(String.class)
                .single();
    }

    private List<String> entries(UUID id) {
        return jdbcClient
                .sql("SELECT entry_type FROM ledger.ledger_entries WHERE reference_id = :id ORDER BY id")
                .param("id", id)
                .query(String.class)
                .list();
    }

    private BigDecimal balance() {
        return jdbcClient
                .sql("SELECT balance FROM ledger.wallets WHERE user_id = :userId")
                .param("userId", userId)
                .query(BigDecimal.class)
                .single();
    }

    /** What the other bank has paid for this order, from its own list. */
    private List<BigDecimal> paidThere(UUID id) {
        Instant now = Instant.now();
        return otherBank.payments(now.minus(Duration.ofHours(1)), now.plus(Duration.ofMinutes(1))).stream()
                .filter(payment -> payment.id().equals(id))
                .map(OtherBank.Payment::amount)
                .toList();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
