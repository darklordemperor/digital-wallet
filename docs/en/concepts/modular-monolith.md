# Modular monolith

**English** · [ภาษาไทย](../../th/concepts/modular-monolith.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Architecture

## Why can several teams own one payment without running separate servers?

The transfer module coordinates the request. The ledger owns balances. Both run inside the backend and can participate in one PostgreSQL transaction. The notification service has its own process and database.

```mermaid
flowchart TD
    N0["Transfer use case"] --> N1["Ledger API"] --> N2["Ledger implementation"] --> N3["Ledger tables"]
    N0 --> N4["Transfer repository"] --> N5["Transfer tables"]
```

## How the wallet implements it

[ModuleArchitectureTest.java · L37](../../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java#L37)

```java
entry("transfer", List.of("shared", "audit", "ledger", "identity", "notification", "recipient")),
```

This is the transfer entry in the dependency allowlist. The permitted modules include identity for user information and ledger for moving money. Being on this list does not grant direct access to another module’s tables.

[ModuleArchitectureTest.java · L94–102](../../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java#L94-L102)

```java
void moduleShouldOnlyBeUsedThroughItsApi(String module) {
    noClasses()
            .that()
            .resideOutsideOfPackages(ROOT + module + "..", CONFIG)
            .should()
            .dependOnClassesThat(
                    resideInAPackage(ROOT + module + "..").and(not(resideInAPackage(ROOT + module + ".api.."))))
            .check(importedClasses);
}
```

The architecture test restricts incoming references to a module’s public API. A caller can use LedgerPosting while the ledger team changes its persistence classes. Shared infrastructure and composition wiring have their own rules.

## What to check

Look at [the module map](../../architecture/spring-boot.svg) and compare the transfer dependencies with the allowlist. A direct import of a ledger JDBC adapter from transfer would cross that boundary.

---

Previous · [Dependency injection](dependency-injection.md) · Next · [Angular Signals](signals.md)
