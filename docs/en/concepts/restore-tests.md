# Backup and restore drills

**English** · [ภาษาไทย](../../th/concepts/restore-tests.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## How do we know a database backup is usable?

A completed dump only establishes that a file was created. This test restores a PostgreSQL dump into a separate test database, compares the contents and checks a financial rule on the restored rows.

```mermaid
flowchart TD
    N0["Test data"] --> N1["Consistent snapshot"] --> N2["Database dump"] --> N3["Restore into test database"]
    N1 --> N4["Source fingerprint"]
    N3 --> N5["Compare fingerprints"]
    N4 --> N5
    N3 --> N6["Check ledger totals"]
```

## How the wallet implements it

[BackupRestoreDrillIntegrationTest.java · L62–68](../../../backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java#L62-L68)

```java
Map<String, String> source;
try (Connection connection = connect(postgres.getDatabaseName())) {
    connection.setAutoCommit(false);
    try (Statement statement = connection.createStatement()) {
        statement.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ");
        String snapshot = singleString(statement, "SELECT pg_export_snapshot()");
        source = fingerprint(connection);
```

The test uses a repeatable-read transaction and exports its snapshot. The source fingerprint and backup can therefore describe the same moment even if the original database changes later.

[BackupRestoreDrillIntegrationTest.java · L88–103](../../../backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java#L88-L103)

```java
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
```

The restored data is compared with the source. A second check counts wallets whose recorded balances disagree with the sum of ledger credits and debits. The expected count is zero.

## What to check

Look at the [test fixture](../../../backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java#L55-L61). The drill covers a logical backup and restoration in a test environment. Recovery time, retention and point-in-time recovery require separate evidence.

---

Previous · [Failure injection and recovery](chaos-testing.md) · Next · [ArchUnit dependency rules](archunit.md)
