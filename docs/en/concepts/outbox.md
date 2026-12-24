# Transactional outbox

**English** · [ภาษาไทย](../../th/concepts/outbox.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Infrastructure and delivery

## Can a payment succeed while Kafka is offline?

The backend stores a message in its own database during the payment. That durable record is a promise to announce the transfer later. The sender does not have to wait for a message broker to acknowledge the announcement.

```mermaid
flowchart TD
    N0["Transfer write"] --> N1["Outbox insert"] --> N2["Commit both"] --> N3["Application sends pending batch"]
    N2 --> N8["CDC mode reads eligible inserts from WAL"] --> N9["Debezium sends event"]
    N3 --> N4["Confirmed"] --> N5["Mark published"]
    N3 --> N6["Unconfirmed"] --> N7["Retry later"]
```

## How the wallet implements it

[TransferUseCase.java · L240](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L240)

```java
outboxEventRepository.insert("TRANSFER", transfer.id(), OUTBOX_EVENT_TYPE, outboxPayload);
```

The event is written through a repository within the same transaction as the money movement. A rollback removes both. Publishing occurs separately, so a slow broker need not extend the wallet lock.

[OutboxEventPublisher.java · L77–91](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L77-L91)

```java
    for (int i = 0; i < confirmations.size(); i++) {
        current = batch.get(i);
        confirmations.get(i).get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        published.add(current.id());
    }
} catch (InterruptedException ex) {
    Thread.currentThread().interrupt();
} catch (ExecutionException | TimeoutException ex) {
    // The rest stays in the outbox for the next run.
    logFailure(current, ex);
}
if (!published.isEmpty()) {
    outboxEventRepository.markPublished(published);
}
return published.size();
```

In the default application mode, the publisher gathers confirmations up to a shared deadline. It marks the confirmed IDs together. An unconfirmed event can have reached Kafka just before a timeout, so another attempt might deliver a duplicate.

## What to check

Compare [the CDC path](change-data-capture.md) and [the meaning of published_at](outbox-routing.md). See [the publisher tests](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisherTest.java). The partial failure scenario checks which IDs can safely be marked before the next run.

---

Previous · [Docker Compose networking](docker-compose.md) · Next · [Kafka events and consumer groups](kafka.md)
