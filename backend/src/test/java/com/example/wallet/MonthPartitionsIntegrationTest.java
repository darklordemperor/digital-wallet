package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.audit.api.AuditChain;
import com.example.wallet.shared.application.port.out.PartitionRepository;
import com.example.wallet.shared.application.port.out.PartitionedTables;
import com.example.wallet.shared.application.usecase.MaintainPartitionsUseCase;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MonthPartitionsIntegrationTest {

    private static final String LEDGER = "ledger.ledger_entries";

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private PartitionRepository partitions;

    @Autowired
    private List<PartitionedTables> modules;

    @Autowired
    private MaintainPartitionsUseCase maintainPartitions;

    @Autowired
    private AuditChain auditChain;

    @Autowired
    private TransactionTemplate transactions;

    @Test
    void everyPartitionedTableShouldBeMaintained() {
        List<String> inDatabase = jdbcClient
                .sql("SELECT partrelid::regclass::text FROM pg_partitioned_table")
                .query(String.class)
                .list();

        assertThat(modules.stream().flatMap(module -> module.tables().stream()))
                .containsExactlyInAnyOrderElementsOf(inDatabase);
    }

    @Test
    void rowsShouldGoToTheirMonthAndOneMonthShouldBeReadAlone() {
        YearMonth far = YearMonth.of(2031, 1);
        List<CompletableFuture<Integer>> instances = IntStream.range(0, 4)
                .mapToObj(
                        i -> CompletableFuture.supplyAsync(() -> partitions.addMonths(LEDGER, far, far.plusMonths(1))))
                .toList();
        // Four instances at once, two new months.
        assertThat(instances.stream().mapToInt(CompletableFuture::join).sum()).isEqualTo(2);

        // The last and the first moment of a month in UTC, written in another time zone.
        assertThat(partitionOfAuditRow("2031-02-01T06:59:59.999999+07:00")).isEqualTo("audit.audit_logs_default");
        partitions.addMonths("audit.audit_logs", far.plusMonths(2), far.plusMonths(2));
        assertThat(partitionOfAuditRow("2031-03-01T07:00:00+07:00")).isEqualTo("audit.audit_logs_2031_03");
        assertThat(partitions.countUnpartitioned("audit.audit_logs")).isEqualTo(1);
        jdbcClient
                .sql("DELETE FROM audit.audit_logs WHERE created_at > '2030-01-01'")
                .update();

        String plan = String.join(
                "\n",
                jdbcClient
                        .sql("EXPLAIN SELECT sum(amount) FROM ledger.ledger_entries WHERE wallet_id = uuidv7()"
                                + " AND created_at >= '2031-01-01Z' AND created_at < '2031-02-01Z'")
                        .query(String.class)
                        .list());
        assertThat(plan).contains("ledger_entries_2031_01").doesNotContain("2031_02", "default");
    }

    @Test
    void maintenanceShouldCreateTheComingMonthsOnce() {
        maintainPartitions.run();
        YearMonth now = YearMonth.now(ZoneOffset.UTC);

        assertThat(partitions.addMonths(LEDGER, now, now.plusMonths(3))).isZero();
        assertThat(partitions.countUnpartitioned(LEDGER)).isZero();
    }

    /** The database can no longer refuse it, because the constraint contains the time. */
    @Test
    void aSecondRowWithTheSamePlaceInTheChainShouldBeNoticed() {
        partitionOfAuditRow(OffsetDateTime.now().toString());
        auditChain.sealPending(Integer.MAX_VALUE);
        assertThat(auditChain.verify().intact()).isTrue();

        transactions.executeWithoutResult(status -> {
            jdbcClient.sql("""
                    INSERT INTO audit.audit_logs
                        (action, entity_type, entity_id, created_at, chain_seq, prev_hash, row_hash)
                    SELECT 'FORGED', entity_type, entity_id, created_at + interval '1 second', chain_seq,
                           prev_hash, row_hash
                    FROM audit.audit_logs WHERE chain_seq IS NOT NULL ORDER BY chain_seq DESC LIMIT 1
                    """).update();
            assertThat(auditChain.verify().intact()).isFalse();
            status.setRollbackOnly();
        });
    }

    private String partitionOfAuditRow(String createdAt) {
        return jdbcClient
                .sql("INSERT INTO audit.audit_logs (action, entity_type, entity_id, created_at)"
                        + " VALUES ('TEST', 'TEST', :entity, CAST(:createdAt AS timestamptz))"
                        + " RETURNING tableoid::regclass::text")
                .param("entity", UUID.randomUUID())
                .param("createdAt", createdAt)
                .query(String.class)
                .single();
    }
}
