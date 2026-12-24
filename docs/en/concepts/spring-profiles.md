# Profiles and startup runners

**English** · [ภาษาไทย](../../th/concepts/spring-profiles.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## Why can a developer get demo wallets on startup?

A profile names an environment. The dev data seeder also requires a separate enabling flag. Both conditions must match before Spring can run this component during startup.

```mermaid
flowchart TD
    N0["Dev profile"] --> N1["Both conditions match"]
    N2["Seeding enabled"] --> N1 --> N3["Application runner"] --> N4["Acquire database lock"] --> N5["Check demo marker"]
    N6["Other profile or disabled"] --> N7["No seeder bean"]
```

## How the wallet implements it

[DevDataSeeder.java · L35–38](../../../backend/src/main/java/com/example/wallet/config/DevDataSeeder.java#L35-L38)

```java
@Component
@Profile("dev")
@ConditionalOnProperty(name = "wallet.seed.enabled", havingValue = "true")
public class DevDataSeeder implements ApplicationRunner {
```

`@Profile` selects dev. `@ConditionalOnProperty` further restricts registration to an enabled seed setting. `ApplicationRunner` gives Spring Boot an entry point to call after the context has been prepared.

[DevDataSeeder.java · L80–94](../../../backend/src/main/java/com/example/wallet/config/DevDataSeeder.java#L80-L94)

```java
public void run(ApplicationArguments args) {
    // Instances that start together: the second one waits, and then finds the data.
    jdbcClient.sql("SET LOCAL lock_timeout = '60s'").update();
    jdbcClient
            .sql("SELECT pg_advisory_xact_lock(:key)")
            .param("key", SEED_LOCK)
            .query()
            .singleRow();
    Integer existing = jdbcClient
            .sql("SELECT COUNT(*) FROM identity.users WHERE email = :email")
            .param("email", DEMO_EMAIL_MARKER)
            .query(Integer.class)
            .single();
    if (existing != null && existing > 0) {
        log.info("Dev mock data already seeded (found {}), skipping.", DEMO_EMAIL_MARKER);
```

Two processes can satisfy the same conditions. The transaction-level advisory lock makes competing seed runs wait their turn. The marker query checks whether the demo user already exists before creating the initial dataset.

## What to check

Read the rest of run in [`DevDataSeeder`](../../../backend/src/main/java/com/example/wallet/config/DevDataSeeder.java). An existing marker skips the initial seed, but the code can still add aliases for an older demo database.

---

Previous · [Conditional beans](conditional-beans.md) · Next · [Servlet filters and request context](servlet-filters.md)
