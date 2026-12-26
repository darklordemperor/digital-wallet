package com.example.wallet;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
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

    /** Each module and the tables it owns, in the schema with the module's name. Add new tables here. */
    static final Map<String, Set<String>> OWNED_TABLES = Map.ofEntries(
            entry("shared", Set.of("outbox_events", "processed_events")),
            entry("audit", Set.of("audit_logs", "audit_archives")),
            entry("ledger", Set.of("wallets", "ledger_entries")),
            entry(
                    "identity",
                    Set.of(
                            "users",
                            "refresh_tokens",
                            "user_totp",
                            "totp_recovery_codes",
                            "mfa_challenges",
                            "email_links",
                            "passkeys",
                            "passkey_challenges")),
            entry("recipient", Set.of("payment_aliases", "saved_recipients")),
            entry("payment", Set.of("topups", "saved_cards", "card_topup_intents", "webhook_deliveries")),
            entry(
                    "transfer",
                    Set.of("transfers", "transfer_reversals", "transfer_otp_challenges", "favorite_transfers")),
            entry("interbank", Set.of("bank_transfers")),
            entry("risk", Set.of("risk_alerts")),
            entry("scheduling", Set.of("scheduled_transfers")),
            entry("reporting", Set.of("daily_wallet_summaries", "monthly_statements")));

    /** Created by old migrations here, but in the database of the notification service now. */
    static final Set<String> HANDED_OVER = Set.of("notifications", "mock_emails");

    /**
     * The back office lists join customers, wallets, entries and transfers, and filter and page over the result. That
     * cannot be put together from separate calls, so this one class is a read model: it may read any table, in
     * read-only transactions. Nothing else in {@code admin} may.
     */
    private static final String READ_MODEL = "JdbcAdminQueryRepository.java";

    /** The seeder fills every module with demo data; the migration changes several modules, like the SQL ones do. */
    private static final Set<String> EXEMPT = Set.of("DevDataSeeder.java", "EncryptRecipientNumbersMigration.java");

    private static final Pattern COMMENTS = Pattern.compile("(?s:/\\*.*?\\*/)|(?m:^\\s*(?://|--).*$)");
    private static final Pattern READ = tableAfter("FROM|JOIN");
    private static final Pattern WRITE = tableAfter("INSERT\\s+INTO|UPDATE|DELETE\\s+FROM");
    private static final Pattern CREATE_TABLE = Pattern.compile(
            "CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?(?:\\w+\\.)?(\\w+)", Pattern.CASE_INSENSITIVE);

    @Test
    void everyTableShouldHaveExactlyOneOwner() {
        List<String> owned = OWNED_TABLES.values().stream().flatMap(Set::stream).toList();
        Set<String> created = files(MIGRATIONS, ".sql")
                .flatMap(file -> matches(CREATE_TABLE, read(file)))
                .filter(table -> !table.startsWith("batch_")) // Spring Batch's own tables
                .filter(table -> !HANDED_OVER.contains(table))
                .collect(Collectors.toSet());

        assertThat(owned).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(created);
    }

    @Test
    void modulesShouldOnlyWriteTheirOwnTables() {
        assertThat(foreignTables(WRITE, file -> false)).isEmpty();
    }

    /** Those are written by shared code, with the names each module gives it. */
    @Test
    void modulesShouldOnlyListTheirOwnEncryptedColumns() {
        Pattern column = Pattern.compile("new EncryptedColumn\\(\\s*\"(\\w+)\\.(\\w+)\"");
        List<String> listed = files(SOURCES, ".java")
                .flatMap(file -> column.matcher(read(file))
                        .results()
                        .peek(match ->
                                assertThat(OWNED_TABLES.get(match.group(1))).contains(match.group(2)))
                        .map(match -> SOURCES.relativize(file).getName(0) + "=" + match.group(1)))
                .toList();
        assertThat(listed)
                .isNotEmpty()
                .allSatisfy(pair -> assertThat(pair.split("=")[0]).isEqualTo(pair.split("=")[1]));
    }

    @Test
    void modulesShouldOnlyListTheirOwnPartitionedTables() {
        Pattern table = Pattern.compile("List\\.of\\(\"(\\w+)\\.(\\w+)\"\\)");
        assertThat(files(SOURCES, "PartitionedTables.java")
                        .flatMap(file -> table.matcher(read(file))
                                .results()
                                .map(match -> SOURCES.relativize(file).getName(0) + "=" + match.group(1))))
                .containsExactlyInAnyOrder("ledger=ledger", "audit=audit");
    }

    @Test
    void modulesShouldOnlyReadTheirOwnTables() {
        assertThat(foreignTables(READ, file -> file.endsWith(READ_MODEL))).isEmpty();
    }

    @Test
    void everyQueryShouldNameTheSchemaOfItsTable() {
        Map<String, String> owners = new HashMap<>();
        OWNED_TABLES.forEach((module, tables) -> tables.forEach(table -> owners.put(table, module)));
        Pattern anyTable = Pattern.compile("\\b(?:FROM|JOIN|INTO|UPDATE)\\s+(?:(\\w+)\\.)?(\\w+)");

        Set<String> wrong = files(SOURCES, ".java")
                .filter(file ->
                        !file.endsWith("EncryptRecipientNumbersMigration.java")) // runs before the schemas exist
                .flatMap(file -> anyTable.matcher(COMMENTS.matcher(read(file)).replaceAll(""))
                        .results()
                        .filter(match -> owners.containsKey(match.group(2)))
                        .filter(match -> !owners.get(match.group(2)).equals(match.group(1)))
                        .map(match -> file.getFileName() + ": " + match.group()))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(wrong).isEmpty();
    }

    @Test
    void tablesOfTheNotificationServiceShouldNotBeUsedHere() {
        assertThat(files(SOURCES, ".java")
                        .filter(file -> Stream.concat(matches(READ, read(file)), matches(WRITE, read(file)))
                                .anyMatch(HANDED_OVER::contains)))
                .isEmpty();
    }

    private static Set<String> foreignTables(Pattern pattern, Predicate<Path> exempt) {
        Set<String> allTables =
                OWNED_TABLES.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        return files(SOURCES, ".java")
                .filter(file -> !EXEMPT.contains(file.getFileName().toString()) && !exempt.test(file))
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
