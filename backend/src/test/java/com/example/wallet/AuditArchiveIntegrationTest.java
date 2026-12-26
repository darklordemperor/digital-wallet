package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.audit.api.AuditArchive;
import com.example.wallet.audit.api.AuditChainVerification;
import com.example.wallet.audit.application.usecase.AuditArchiveUseCase;
import com.example.wallet.audit.application.usecase.AuditChainUseCase;
import com.example.wallet.shared.application.port.out.PartitionRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

/** The seal job is off, so that only this test changes the chain. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"wallet.audit-chain.enabled=false", "wallet.audit-archive.keep-months=12"})
class AuditArchiveIntegrationTest {

    private static final String BUCKET = "wallet-archive";
    private static final String KEY = "test";
    private static final String SECRET = "test-secret-key";

    private static final GenericContainer<?> STORAGE = new GenericContainer<>("versity/versitygw:v1.12.0")
            .withEnv("ROOT_ACCESS_KEY", KEY)
            .withEnv("ROOT_SECRET_KEY", SECRET)
            .withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint(
                    "sh",
                    "-c",
                    "mkdir -p /data/buckets /data/versions && exec versitygw --port :7070 posix"
                            + " --versioning-dir /data/versions /data/buckets"))
            .withExposedPorts(7070);

    private static S3Client s3;

    @Autowired
    private AuditArchiveUseCase auditArchive;

    @Autowired
    private AuditChainUseCase auditChain;

    @Autowired
    private PartitionRepository partitions;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transactions;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        STORAGE.start();
        registry.add("wallet.audit-archive.s3.endpoint", AuditArchiveIntegrationTest::endpoint);
        registry.add("wallet.audit-archive.s3.access-key", () -> KEY);
        registry.add("wallet.audit-archive.s3.secret-key", () -> SECRET);
    }

    @BeforeAll
    static void createBucket() {
        STORAGE.start();
        s3 = S3Client.builder()
                .endpointOverride(URI.create(endpoint()))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(KEY, SECRET)))
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .build();
        s3.createBucket(request -> request.bucket(BUCKET).objectLockEnabledForBucket(true));
    }

    @AfterAll
    static void stop() {
        s3.close();
        STORAGE.stop();
    }

    /** Other months of an earlier test are gone from the database already. */
    @BeforeEach
    void sealEverything() {
        auditChain.sealPending(Integer.MAX_VALUE);
    }

    @Test
    void anOldMonthShouldMoveToTheStorageAndStayReadable() throws IOException {
        YearMonth month = YearMonth.of(2024, 3);
        UUID entity = UUID.randomUUID();
        addRows(month, entity, 3);
        addRows(YearMonth.now(ZoneOffset.UTC), UUID.randomUUID(), 2);
        auditChain.sealPending(Integer.MAX_VALUE);

        assertThat(auditArchive.run()).isEqualTo(1);

        assertThat(partitionExists("2024_03")).isFalse();
        assertThat(rowsOf(entity)).isZero();
        assertThat(auditArchive.months())
                .filteredOn(m -> m.month().equals(month))
                .singleElement()
                .satisfies(m -> assertThat(m.rows()).isEqualTo(3));
        AuditArchive.ArchiveContent content = auditArchive.read(month, entity, 2);
        assertThat(content.intact()).isTrue();
        assertThat(content.rowsChecked()).isEqualTo(3);
        assertThat(content.entries())
                .extracting(AuditArchive.ArchiveEntry::requestId)
                .containsExactly("archive-2", "archive-1");

        // The chain steps over the missing rows, and it goes on after them.
        assertThat(auditChain.verify().intact()).isTrue();
        addRows(YearMonth.now(ZoneOffset.UTC), UUID.randomUUID(), 1);
        auditChain.sealPending(Integer.MAX_VALUE);
        assertThat(auditChain.verify().intact()).isTrue();
        assertThat(auditArchive.run()).isZero();
    }

    @Test
    void nobodyShouldBeAbleToDeleteAnArchive() throws IOException {
        YearMonth month = YearMonth.of(2024, 4);
        archive(month, UUID.randomUUID());

        S3Object file = file(month);
        String version =
                s3.headObject(request -> request.bucket(BUCKET).key(file.key())).versionId();
        assertThatThrownBy(() -> s3.deleteObject(
                        request -> request.bucket(BUCKET).key(file.key()).versionId(version)))
                .isInstanceOf(S3Exception.class);
    }

    @Test
    void aChangedFileShouldBeNoticed() throws IOException {
        YearMonth month = YearMonth.of(2024, 5);
        UUID entity = UUID.randomUUID();
        archive(month, entity);

        // The storage keeps the old version, but the newest one is what everybody reads.
        S3Object file = file(month);
        String text;
        try (GZIPInputStream in = new GZIPInputStream(
                s3.getObject(request -> request.bucket(BUCKET).key(file.key())))) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        ByteArrayOutputStream changed = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(changed)) {
            out.write(text.replace("archive-1", "archive-9").getBytes(StandardCharsets.UTF_8));
        }
        s3.putObject(request -> request.bucket(BUCKET).key(file.key()), RequestBody.fromBytes(changed.toByteArray()));

        AuditArchive.ArchiveContent content = auditArchive.read(month, entity, 10);
        assertThat(content.intact()).isFalse();
        assertThat(content.entries()).isEmpty();

        // Not a file of ours at all.
        s3.putObject(request -> request.bucket(BUCKET).key(file.key()), RequestBody.fromString("nothing"));
        assertThat(auditArchive.read(month, entity, 10).intact()).isFalse();
    }

    @Test
    void aGapShouldNotBeExplainedWithoutTheKey() throws IOException {
        archive(YearMonth.of(2024, 6), UUID.randomUUID());

        // Somebody deletes more rows than were archived and adjusts the entry to match.
        jdbcClient
                .sql("UPDATE audit.audit_archives SET row_count = row_count + 1 WHERE month = '2024-06-01'")
                .update();
        try {
            AuditChainVerification result = auditChain.verify();
            assertThat(result.intact()).isFalse();
            assertThat(result.reason()).isEqualTo("ARCHIVE_SEAL_MISMATCH");
        } finally {
            jdbcClient
                    .sql("UPDATE audit.audit_archives SET row_count = row_count - 1 WHERE month = '2024-06-01'")
                    .update();
        }

        // Without the entry the missing rows are a gap, as long as there is a row after them.
        addRows(YearMonth.now(ZoneOffset.UTC), UUID.randomUUID(), 1);
        auditChain.sealPending(Integer.MAX_VALUE);
        transactions.executeWithoutResult(tx -> {
            jdbcClient
                    .sql("DELETE FROM audit.audit_archives WHERE month = '2024-06-01'")
                    .update();
            assertThat(auditChain.verify().reason()).isEqualTo("SEQUENCE_GAP");
            tx.setRollbackOnly();
        });
        assertThat(auditChain.verify().intact()).isTrue();
    }

    @Test
    void aDamagedMonthShouldStayInTheDatabase() {
        YearMonth month = YearMonth.of(2024, 7);
        UUID entity = UUID.randomUUID();
        addRows(month, entity, 3);
        auditChain.sealPending(Integer.MAX_VALUE);
        change(entity, "forged");
        try {
            assertThatThrownBy(() -> auditArchive.run())
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("damaged");
            assertThat(rowsOf(entity)).isEqualTo(3);
        } finally {
            change(entity, "archive-1");
        }
    }

    @Test
    void aMonthInUseShouldWaitForTheNextRun() {
        YearMonth month = YearMonth.of(2024, 8);
        UUID entity = UUID.randomUUID();
        addRows(month, entity, 3);
        auditChain.sealPending(Integer.MAX_VALUE);

        transactions.executeWithoutResult(tx -> {
            assertThat(rowsOf(entity)).isEqualTo(3);
            var otherThread = CompletableFuture.supplyAsync(this::runArchive);
            assertThatThrownBy(otherThread::join).hasStackTraceContaining("lock timeout");
        });
        assertThat(rowsOf(entity)).isEqualTo(3);
    }

    @Test
    void twoInstancesAtTheSameTimeShouldMoveAMonthOnce() {
        addRows(YearMonth.of(2024, 9), UUID.randomUUID(), 3);
        auditChain.sealPending(Integer.MAX_VALUE);

        var first = CompletableFuture.supplyAsync(this::runArchive);
        var second = CompletableFuture.supplyAsync(this::runArchive);

        assertThat(first.join() + second.join()).isEqualTo(1);
        assertThat(auditChain.verify().intact()).isTrue();
    }

    private int runArchive() {
        try {
            return auditArchive.run();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void archive(YearMonth month, UUID entity) throws IOException {
        addRows(month, entity, 3);
        auditChain.sealPending(Integer.MAX_VALUE);
        auditArchive.run();
        assertThat(rowsOf(entity)).isZero();
    }

    private void addRows(YearMonth month, UUID entity, int count) {
        partitions.addMonths("audit.audit_logs", month, month);
        for (int i = 0; i < count; i++) {
            jdbcClient
                    .sql("""
                            INSERT INTO audit.audit_logs
                                (id, action, entity_type, entity_id, request_id, metadata, created_at)
                            VALUES (gen_random_uuid(), 'ARCHIVE_TEST', 'TEST', :entity, :request, '{"a": 1}', :at)
                            """)
                    .param("entity", entity)
                    .param("request", "archive-" + i)
                    .param("at", OffsetDateTime.of(month.atDay(1), LocalTime.of(1, i), ZoneOffset.UTC))
                    .update();
        }
    }

    private void change(UUID entity, String requestId) {
        jdbcClient
                .sql("ALTER TABLE audit.audit_logs DISABLE TRIGGER trg_audit_logs_guard")
                .update();
        jdbcClient.sql("""
                        UPDATE audit.audit_logs SET request_id = :request
                        WHERE entity_id = :entity AND request_id NOT IN ('archive-0', 'archive-2')
                        """).param("request", requestId).param("entity", entity).update();
        jdbcClient
                .sql("ALTER TABLE audit.audit_logs ENABLE TRIGGER trg_audit_logs_guard")
                .update();
    }

    private long rowsOf(UUID entity) {
        return jdbcClient
                .sql("SELECT count(*) FROM audit.audit_logs WHERE entity_id = :entity")
                .param("entity", entity)
                .query(Long.class)
                .single();
    }

    private boolean partitionExists(String suffix) {
        return jdbcClient
                .sql("SELECT to_regclass('audit.audit_logs_" + suffix + "') IS NOT NULL")
                .query(Boolean.class)
                .single();
    }

    private static S3Object file(YearMonth month) {
        return s3.listObjectsV2(request -> request.bucket(BUCKET).prefix("audit-logs/" + month))
                .contents()
                .getFirst();
    }

    private static String endpoint() {
        return "http://" + STORAGE.getHost() + ":" + STORAGE.getMappedPort(7070);
    }
}
