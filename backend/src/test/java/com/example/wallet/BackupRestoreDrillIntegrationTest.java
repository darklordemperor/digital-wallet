package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Backup and restore drill: the same {@code pg_dump -Fc} / {@code pg_restore} commands as
 * {@code scripts/backup-db.ps1} and {@code scripts/restore-db.ps1}, run inside the Postgres container.
 *
 * <p>The dump is taken from a snapshot exported by an open REPEATABLE READ transaction, and the
 * fingerprint of every table is computed in that same transaction, so background jobs writing during
 * the drill cannot make the comparison flaky.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BackupRestoreDrillIntegrationTest {

    private static final String DUMP_FILE = "/tmp/wallet-drill.dump";
    private static final String RESTORE_DB = "wallet_restore_drill";

    @Autowired
    private PostgreSQLContainer postgres;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Test
    void restoredDatabaseShouldBeIdenticalAndKeepTheLedgerBalanced() throws Exception {
        for (int i = 0; i < 3; i++) {
            User user = userRepository.insert("drill-" + UUID.randomUUID() + "@example.com", "hash", "Drill");
            walletRepository.insert(user.id());
            topupUseCase.execute(user.id(), "drill-" + UUID.randomUUID(), new BigDecimal("125.50"), "req");
        }

        Map<String, String> source;
        try (Connection connection = connect(postgres.getDatabaseName())) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ");
                String snapshot = singleString(statement, "SELECT pg_export_snapshot()");
                source = fingerprint(connection);
                exec(
                        "pg_dump",
                        "-Fc",
                        "--no-owner",
                        "--snapshot=" + snapshot,
                        "-U",
                        postgres.getUsername(),
                        "-d",
                        postgres.getDatabaseName(),
                        "-f",
                        DUMP_FILE);
            }
            connection.commit();
        }

        exec("dropdb", "--if-exists", "-U", postgres.getUsername(), RESTORE_DB);
        exec("createdb", "-U", postgres.getUsername(), RESTORE_DB);
        exec("pg_restore", "--no-owner", "--exit-on-error", "-U", postgres.getUsername(), "-d", RESTORE_DB, DUMP_FILE);

        try (Connection restored = connect(RESTORE_DB)) {
            assertThat(fingerprint(restored)).isEqualTo(source);
            assertThat(source)
                    .containsKeys(
                            "ledger.wallets",
                            "ledger.ledger_entries",
                            "payment.topups",
                            "public.flyway_schema_history");
            try (Statement statement = restored.createStatement()) {
                // Every wallet balance must still equal the sum of its ledger entries.
                assertThat(singleLong(statement, """
                        SELECT count(*) FROM ledger.wallets w
                        WHERE w.balance <> COALESCE((SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amount
                                                                    ELSE -l.amount END)
                                                     FROM ledger.ledger_entries l WHERE l.wallet_id = w.id), 0)
                        """)).isZero();
                assertThat(singleLong(statement, "SELECT count(*) FROM flyway_schema_history WHERE NOT success"))
                        .isZero();
            }
        } finally {
            exec("dropdb", "--if-exists", "-U", postgres.getUsername(), RESTORE_DB);
        }
    }

    /** Row count plus an order-independent md5 of every row, per table in every schema. */
    private static Map<String, String> fingerprint(Connection connection) throws SQLException {
        List<String> tables = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT schemaname || '.' || tablename FROM pg_tables"
                        + " WHERE schemaname NOT IN ('pg_catalog', 'information_schema') ORDER BY 1")) {
            while (rs.next()) {
                tables.add(rs.getString(1));
            }
        }
        Map<String, String> result = new TreeMap<>();
        try (Statement statement = connection.createStatement()) {
            for (String table : tables) {
                result.put(
                        table,
                        singleString(
                                statement,
                                "SELECT count(*) || ':' || COALESCE(md5(string_agg(t::text,"
                                        + " '|' ORDER BY t::text)), '-') FROM " + table + " t"));
            }
        }
        return result;
    }

    private Connection connect(String database) throws SQLException {
        String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
        return DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
    }

    private void exec(String... command) throws Exception {
        ExecResult result = postgres.execInContainer(command);
        assertThat(result.getExitCode())
                .as("%s failed: %s", command[0], result.getStderr())
                .isZero();
    }

    private static String singleString(Statement statement, String sql) throws SQLException {
        try (ResultSet rs = statement.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static long singleLong(Statement statement, String sql) throws SQLException {
        try (ResultSet rs = statement.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
