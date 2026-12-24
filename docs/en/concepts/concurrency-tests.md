# Coordinated concurrency tests

**English** · [ภาษาไทย](../../th/concepts/concurrency-tests.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## How do we test ten attempts to spend the same 500 THB?

Ten sequential requests would check the balance rule but might never expose a race. The test prepares ten workers and releases them together. Every request uses a distinct key, so duplicate suppression cannot explain the outcome.

```mermaid
flowchart TD
    N0["Ten workers ready"] --> N1["Release start latch"] --> N2["Ten requests of 100 THB"]
    N2 --> N3["Five accepted"]
    N2 --> N4["Five insufficient funds"]
    N3 --> N5["Verify both balances"]
    N4 --> N5
```

## How the wallet implements it

[TransferIntegrationTest.java · L191–206](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L191-L206)

```java
int totalRequests = 10;
CountDownLatch ready = new CountDownLatch(totalRequests);
CountDownLatch start = new CountDownLatch(1);
ExecutorService executor = Executors.newFixedThreadPool(totalRequests);

List<Future<TransferResult>> futures = new ArrayList<>();
int succeeded = 0;
int insufficientCount = 0;
try {
    for (int i = 0; i < totalRequests; i++) {
        String key = "race-" + i + "-" + UUID.randomUUID();
        futures.add(executor.submit(
                transferTask(ready, start, alice.userId(), key, bob.email(), new BigDecimal("100.00"))));
    }
    ready.await();
    start.countDown();
```

The ready latch waits for the workers. A separate start latch releases them. The thread pool has enough workers to reach the barrier. The operating system and database still determine the order of execution.

[TransferIntegrationTest.java · L224–227](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L224-L227)

```java
assertThat(succeeded).isEqualTo(5);
assertThat(insufficientCount).isEqualTo(5);
assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("0.00");
assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("500.00");
```

The fixture starts with 500 THB. The expected result is five successful transfers and five rejections with 0 THB left and 500 THB received. The test does not require a particular request to win.

## What to check

Compare [opposite-direction transfers](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L231) and [duplicate submissions](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L280). These exercise lock ordering and idempotency respectively. Passing one schedule cannot prove that every possible interleaving is safe.

---

Previous · [Spring Boot and MockMvc integration tests](mockmvc.md) · Next · [Failure injection and recovery](chaos-testing.md)
