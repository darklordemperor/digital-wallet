# Database timeouts and retryable failures

**English** · [ภาษาไทย](../../th/concepts/database-timeouts.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## How long should the wallet wait for a locked row?

Several clocks protect different stages of a request. Waiting for a pool connection, waiting for a lock and waiting for a network response are different problems. Their timeout values are not a single end-to-end deadline.

```mermaid
flowchart TD
    N0["Borrow connection"] --> N1["Execute statement"] --> N2["Wait for row lock"]
    N2 --> N3["Lock timeout"] --> N4["Database busy response"]
    N1 --> N5["Statement timeout"] --> N4
    N6["Silent network"] --> N7["Driver socket timeout"]
```

## How the wallet implements it

[application.yml · L12–18](../../../backend/src/main/resources/application.yml#L12-L18)

```yaml
data-source-properties:
  # Client-side guard for a silent network (packets dropped, no RST): without it a query waits forever.
  # Kept above statement_timeout so the server-side timeout (-> DATABASE_BUSY) normally fires first.
  socketTimeout: ${DB_SOCKET_TIMEOUT_SECONDS:35}
# Server-side guards for every pooled connection: a runaway query or a lock held by a stuck transaction
# fails (-> 503 DATABASE_BUSY, safe to retry with the same Idempotency-Key) instead of piling up requests.
connection-init-sql: "SET statement_timeout = '${DB_STATEMENT_TIMEOUT:30s}'; SET lock_timeout = '${DB_LOCK_TIMEOUT:5s}'"
```

The backend defaults to a five-second lock timeout and a thirty-second statement timeout. A thirty-five-second socket timeout is a separate driver guard for a silent connection. The pool applies the SQL settings when it creates a connection.

[DatabaseResilienceIntegrationTest.java · L85–103](../../../backend/src/test/java/com/example/wallet/DatabaseResilienceIntegrationTest.java#L85-L103)

```java
try {
    mockMvc.perform(topup(bearer, key))
            .andExpect(status().isServiceUnavailable())
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
            .andExpect(jsonPath("$.code").value("DATABASE_BUSY"))
            .andExpect(jsonPath("$.requestId").isNotEmpty());
} finally {
    release.countDown();
    holder.get(10, TimeUnit.SECONDS);
}

mockMvc.perform(topup(bearer, key)).andExpect(status().isCreated());
mockMvc.perform(topup(bearer, key)).andExpect(status().isCreated());
BigDecimal balance = jdbcClient
        .sql("SELECT balance FROM ledger.wallets WHERE id = :id")
        .param("id", walletId)
        .query(BigDecimal.class)
        .single();
assertThat(balance).isEqualByComparingTo("75.00");
```

The integration test holds a row lock, expects HTTP 503 with DATABASE_BUSY and a retry hint, then releases the lock. It submits the same top-up key again and verifies one 75 THB credit.

## What to check

Compare [the database outage test](chaos-testing.md) with this lock test. Even if the browser times out first, keep the original payment key so the server can identify a retry.

---

Previous · [HikariCP connection pooling](connection-pooling.md) · Next · [Docker multi-stage builds](docker-images.md)
