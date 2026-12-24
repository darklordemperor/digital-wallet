# Spring Boot and MockMvc integration tests

**English** · [ภาษาไทย](../../th/concepts/mockmvc.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## How do we know an error response left the balances intact?

An HTTP response tells a client what the server decided. A database assertion tells us what the server actually stored. The transfer test checks both after a request tries to reuse a payment key with changed details.

```mermaid
flowchart TD
    N0["MockMvc request"] --> N1["Spring filters and controller"] --> N2["Transfer use case"] --> N3["PostgreSQL"]
    N2 --> N4["HTTP 409 and problem code"]
    N3 --> N5["Check balances and entries"]
```

## How the wallet implements it

[TransferIntegrationTest.java · L111–118](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L111-L118)

```java
mockMvc.perform(post("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(conflictingPayload))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
```

MockMvc exercises Spring’s request handling inside the test process. The test sends an authenticated JSON request with the original payment key and a conflicting payload. It checks status, media type and the specific error code.

[TransferIntegrationTest.java · L120–130](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L120-L130)

```java
assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("749.50");
assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("250.50");

// Verify 2 ledger entries (TRANSFER_OUT + TRANSFER_IN), 1 audit log, 1 unpublished outbox event
Integer ledgerCount = jdbcClient
        .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE reference_type = 'TRANSFER'"
                + " AND reference_id = :id")
        .param("id", transferId)
        .query(Integer.class)
        .single();
assertThat(ledgerCount).isEqualTo(2);
```

The assertions check the expected balances left by the first transfer. The JDBC query then counts ledger entries for that transfer ID. A correct error body would be insufficient if a second debit had already occurred.

## What to check

Compare this with [Playwright](playwright.md). MockMvc covers Spring routing and persistence here, while a browser test also encounters the frontend, proxy and rendered controls.

---

Previous · [Testcontainers and Spring service connections](testcontainers.md) · Next · [Coordinated concurrency tests](concurrency-tests.md)
