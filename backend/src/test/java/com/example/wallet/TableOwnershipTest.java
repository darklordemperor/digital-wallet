package com.example.wallet;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Boundaries of the modules inside SQL, which ArchUnit cannot see: every table has one owner, and only the owner
 * touches it. It reads the sources as text, so it finds tables named after FROM, JOIN, INTO or UPDATE.
 */
class TableOwnershipTest {

    private static final Path SOURCES = Path.of("src/main/java/com/example/wallet");
    private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");

    /** Each module and the tables it owns. Add new tables here. */
    private static final Map<String, Set<String>> OWNED_TABLES = Map.ofEntries(
            entry("shared", Set.of("outbox_events", "processed_events")),
            entry("audit", Set.of("audit_logs")),
            entry("ledger", Set.of("wallets", "ledger_entries")),
            entry("identity", Set.of("users", "refresh_tokens", "user_totp", "totp_recovery_codes", "mfa_challenges")),
            entry("notification", Set.of("notifications", "mock_emails")),
            entry("recipient", Set.of("payment_aliases", "saved_recipients")),
            entry("payment", Set.of("topups", "saved_cards", "card_topup_intents", "webhook_deliveries")),
            entry(
                    "transfer",
                    Set.of("transfers", "transfer_reversals", "transfer_otp_challenges", "favorite_transfers")),
            entry("risk", Set.of("risk_alerts")),
            entry("scheduling", Set.of("scheduled_transfers")),
            entry("reporting", Set.of("daily_wallet_summaries", "monthly_statements")));

    /**
     * The back office lists join customers, wallets, entries and transfers, and filter and page over the result. That
     * cannot be put together from separate calls, so this one class is a read model: it may read any table, in
     * read-only transactions. Nothing else in {@code admin} may.
     */
    private static final String READ_MODEL = "JdbcAdminQueryRepository.java";

    /**
     * Reads of another module's table that are still there, as "module -> table". The list must match the code exactly,
     * so a new one fails the build and a removed one has to be deleted here.
     */
    private static final Set<String> KNOWN_FOREIGN_READS = Set.of(
            "reporting -> ledger_entries",
            "reporting -> wallets",
            "risk -> transfers",
            "risk -> users",
            "transfer -> ledger_entries",
            "transfer -> users",
            "transfer -> wallets");

    /** Fills every module with demo data in the dev profile, so it writes to all of them. */
    private static final String DEV_SEEDER = "DevDataSeeder.java";

    private static final Pattern COMMENTS = Pattern.compile("(?s:/\\*.*?\\*/)|(?m:^\\s*(?://|--).*$)");
    private static final Pattern READ = tableAfter("FROM|JOIN");
    private static final Pattern WRITE = tableAfter("INSERT\\s+INTO|UPDATE|DELETE\\s+FROM");
    private static final Pattern CREATE_TABLE =
            Pattern.compile("CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?(\\w+)", Pattern.CASE_INSENSITIVE);

    @Test
    void everyTableShouldHaveExactlyOneOwner() {
        List<String> owned = OWNED_TABLES.values().stream().flatMap(Set::stream).toList();
        Set<String> created = files(MIGRATIONS, ".sql")
                .flatMap(file -> matches(CREATE_TABLE, read(file)))
                .filter(table -> !table.startsWith("batch_")) // Spring Batch's own tables
                .collect(Collectors.toSet());

        assertThat(owned).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(created);
    }

    @Test
    void modulesShouldOnlyWriteTheirOwnTables() {
        assertThat(foreignTables(WRITE, file -> false)).isEmpty();
    }

    @Test
    void modulesShouldOnlyReadTheirOwnTablesExceptTheKnownOnes() {
        assertThat(foreignTables(READ, file -> file.endsWith(READ_MODEL)))
                .containsExactlyInAnyOrderElementsOf(KNOWN_FOREIGN_READS);
    }

    private static Set<String> foreignTables(Pattern pattern, Predicate<Path> exempt) {
        Set<String> allTables =
                OWNED_TABLES.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        return files(SOURCES, ".java")
                .filter(file -> !file.endsWith(DEV_SEEDER) && !exempt.test(file))
                .flatMap(file -> {
                    String module = SOURCES.relativize(file).getName(0).toString();
                    Set<String> own = OWNED_TABLES.getOrDefault(module, Set.of());
                    return matches(pattern, COMMENTS.matcher(read(file)).replaceAll(""))
                            .filter(allTables::contains)
                            .filter(table -> !own.contains(table))
                            .map(table -> module + " -> " + table);
                })
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Pattern tableAfter(String keywords) {
        return Pattern.compile("\\b(?:" + keywords + ")\\s+(?:\\w+\\.)?(\\w+)", Pattern.CASE_INSENSITIVE);
    }

    private static Stream<String> matches(Pattern pattern, String text) {
        return pattern.matcher(text).results().map(match -> match.group(1).toLowerCase(Locale.ROOT));
    }

    private static Stream<Path> files(Path root, String extension) {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(path -> path.toString().endsWith(extension)).toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
