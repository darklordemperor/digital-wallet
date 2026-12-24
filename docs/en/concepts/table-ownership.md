# SQL table ownership tests

**English** · [ภาษาไทย](../../th/concepts/table-ownership.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Architecture and contracts

## Can one module accidentally read another module’s tables?

A SQL string can mention another module’s table without importing a Java class from that module. A second set of tests compares migrations, table ownership and SQL references in source files.

```mermaid
flowchart TD
    N0["Flyway table definitions"] --> N1["Compare with owner map"]
    N2["Module ownership map"] --> N1
    N3["Module SQL"] --> N4["Check reads and writes"]
    N2 --> N4
```

## How the wallet implements it

[TableOwnershipTest.java · L66–75](../../../backend/src/test/java/com/example/wallet/TableOwnershipTest.java#L66-L75)

```java
void everyTableShouldHaveExactlyOneOwner() {
    List<String> owned = OWNED_TABLES.values().stream().flatMap(Set::stream).toList();
    Set<String> created = files(MIGRATIONS, ".sql")
            .flatMap(file -> matches(CREATE_TABLE, read(file)))
            .filter(table -> !table.startsWith("batch_")) // Spring Batch's own tables
            .filter(table -> !HANDED_OVER.contains(table))
            .collect(Collectors.toSet());

    assertThat(owned).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(created);
}
```

The test collects the declared tables and checks for duplicates and missing owners. Adding a table to a migration also requires deciding which module owns it.

[TableOwnershipTest.java · L108–116](../../../backend/src/test/java/com/example/wallet/TableOwnershipTest.java#L108-L116)

```java
@Test
void modulesShouldOnlyReadTheirOwnTables() {
    assertThat(foreignTables(READ, file -> file.endsWith(READ_MODEL))).isEmpty();
}

@Test
void everyQueryShouldNameTheSchemaOfItsTable() {
    Map<String, String> owners = new HashMap<>();
    OWNED_TABLES.forEach((module, tables) -> tables.forEach(table -> owners.put(table, module)));
```

Reads are checked against the module’s tables, with an explicit exception for the administrative read model. Another rule checks schema qualification. Writes have [their own check](../../../backend/src/test/java/com/example/wallet/TableOwnershipTest.java#L78-L80) without that read exception.

## What to check

Compare this source inspection with [ArchUnit](archunit.md). The tests catch different dependency paths. They do not act as database permissions or prove that every dynamically assembled query is correct.

---

Previous · [ArchUnit dependency rules](archunit.md) · Next · [Angular architecture lint rules](eslint-boundaries.md)
