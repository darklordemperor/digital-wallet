# ArchUnit dependency rules

**English** · [ภาษาไทย](../../th/concepts/archunit.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Architecture and contracts

## Can a change pass functional tests and still break the architecture?

A calculation could keep returning the right answer after importing a web framework into a domain class. ArchUnit checks relationships among compiled classes so the team can enforce the dependency rules during a test run.

```mermaid
flowchart TD
    N0["Compile Java"] --> N1["Import application classes"] --> N2["Evaluate layer rules"]
    N2 --> N3["Allowed dependencies"] --> N4["Pass"]
    N2 --> N5["Forbidden dependency"] --> N6["Report offending classes"]
```

## How the wallet implements it

[ArchitectureTest.java · L16–21](../../../backend/src/test/java/com/example/wallet/ArchitectureTest.java#L16-L21)

```java
@BeforeAll
static void setUp() {
    importedClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.example.wallet");
}
```

The importer reads the wallet package once for this test class and excludes tests. This gives the rules a view of production dependencies without treating test fixtures as application code.

[ArchitectureTest.java · L23–33](../../../backend/src/test/java/com/example/wallet/ArchitectureTest.java#L23-L33)

```java
@Test
void domainShouldNotDependOnSpringApplicationOrAdapter() {
    noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "..application..", "..adapter..", "..config..")
            .allowEmptyShould(true)
            .check(importedClasses);
}
```

A domain class must not depend on Spring, application services, adapters or configuration. A violation exposes the offending relationship. [ModuleArchitectureTest](../../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java#L94-L102) adds a separate restriction on which packages other modules may use.

## What to check

From `backend/`, run `.\mvnw.cmd "-Dtest=ArchitectureTest,ModuleArchitectureTest" test`. When a failure names two classes, locate the caller first and check whether it should depend on a public module API.

---

Previous · [Backup and restore drills](restore-tests.md) · Next · [SQL table ownership tests](table-ownership.md)
