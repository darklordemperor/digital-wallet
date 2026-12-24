# Java data migrations

**English** · [ภาษาไทย](../../th/concepts/java-migrations.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Schema and migrations

## Why is there no V19 SQL file between V18 and V20?

V19 changes existing recipient numbers from plain values into protected values. The transformation needs the application’s cipher and lookup rules. A Java migration can call that code while Flyway still determines when to run it.

```mermaid
flowchart TD
    N0["Old recipient values"] --> N1["V19 Java migration"] --> N2["Calculate lookup indexes"] --> N3["Encrypt values"] --> N4["Apply new constraints"] --> N5["V20 schema move"]
```

## How the wallet implements it

[EncryptRecipientNumbersMigration.java · L40–58](../../../backend/src/main/java/com/example/wallet/config/EncryptRecipientNumbersMigration.java#L40-L58)

```java
@Override
public MigrationVersion getVersion() {
    return MigrationVersion.fromVersion("19");
}

@Override
public String getDescription() {
    return "encrypt recipient numbers";
}

@Override
public Integer getChecksum() {
    return null;
}

@Override
public boolean canExecuteInTransaction() {
    return true;
}
```

The Java class declares version 19 and allows execution inside a transaction. This implementation returns no checksum. A reviewer should inspect its source and upgrade tests instead of relying on a checksum comparison for this step.

[EncryptRecipientNumbersMigration.java · L84–90](../../../backend/src/main/java/com/example/wallet/config/EncryptRecipientNumbersMigration.java#L84-L90)

```java
rewrite(connection, "payment_aliases", "alias_value", "alias_value_index", cipher::index);
rewrite(connection, "saved_recipients", "recipient_value", "recipient_value_index", cipher::index);
rewrite(connection, "payment_aliases", "alias_value", "alias_value", this::encrypt);
rewrite(connection, "saved_recipients", "recipient_value", "recipient_value", this::encrypt);
rewrite(connection, "favorite_transfers", "recipient_value", "recipient_value", this::encrypt);
rewrite(connection, "scheduled_transfers", "recipient_value", "recipient_value", this::encrypt);
rewrite(connection, "transfers", "recipient_value", "recipient_value", this::encrypt);
```

The rewrite derives search indexes before replacing the original numbers. That order matters because a later lookup starts from the customer’s number. The same migration covers saved recipients, favorites, schedules and earlier transfers.

## What to check

Read [the migration test](../../../backend/src/test/java/com/example/wallet/EncryptRecipientNumbersMigrationTest.java#L34). It checks that old values can still be found and decrypted and that uniqueness survives. See [personal data protection](personal-data.md) for normal application writes after migration.

---

Previous · [Flyway versioned migrations](flyway.md) · Next · [PostgreSQL schemas by module](schema-ownership.md)
