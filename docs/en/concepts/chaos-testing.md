# Failure injection and recovery

**English** · [ภาษาไทย](../../th/concepts/chaos-testing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## If PostgreSQL briefly disappears, will a retry credit the wallet twice?

The chaos integration suite puts test dependencies behind controllable proxies. It can interrupt connectivity and then restore it within one test. This lets the team inspect both the customer-visible failure and the eventual money movement.

```mermaid
flowchart TD
    N0["Top up 75 THB"] --> N1["Test database unavailable"] --> N2["Bounded HTTP 503"] --> N3["Connection restored"] --> N4["Retry same key"] --> N5["Replay same key"] --> N6["One credit of 75 THB"]
```

## How the wallet implements it

[ChaosIntegrationTest.java · L139–151](../../../backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java#L139-L151)

```java
void databaseOutageShouldFailFastWith503AndARetryWithTheSameKeyShouldCreditOnce() throws Exception {
    String token = register("chaos-outage");
    String key = "chaos-" + UUID.randomUUID();

    postgresProxy.disable();
    long started = System.nanoTime();
    MockHttpServletResponse failed = topup(token, key, "75.00");
    long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

    assertThat(failed.getStatus()).isEqualTo(503);
    assertThat(failed.getHeader("Retry-After")).isNotBlank();
    assertThat(json(failed).get("code").asText()).isEqualTo("SERVICE_UNAVAILABLE");
    assertThat(elapsedMs).as("fails fast instead of hanging").isLessThan(10_000);
```

The test measures elapsed time as well as the status. It expects a retry hint and a service-unavailable problem code. The ten-second bound belongs to this scenario. It is not a production latency target.

[ChaosIntegrationTest.java · L153–162](../../../backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java#L153-L162)

```java
postgresProxy.enable();
awaitReady();

MockHttpServletResponse first = topup(token, key, "75.00");
MockHttpServletResponse replay = topup(token, key, "75.00");
assertThat(first.getStatus()).isEqualTo(201);
assertThat(replay.getStatus()).as("idempotent replay").isIn(200, 201);
assertThat(json(replay).get("topupId").asText())
        .isEqualTo(json(first).get("topupId").asText());
assertThat(balance(token)).isEqualByComparingTo("75.00");
```

After restoring connectivity, the test waits for readiness and repeats the instruction with the original key. The response IDs must agree, and the final balance must contain one credit.

## What to check

See [the slow Redis scenario](../../../backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java#L181-L202). A database outage and a degraded rate limiter use different recovery paths. Check the expected user outcome for each dependency before interpreting a failure.

---

Previous · [Coordinated concurrency tests](concurrency-tests.md) · Next · [Backup and restore drills](restore-tests.md)
