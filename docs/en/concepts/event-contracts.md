# Kafka event contract tests

**English** · [ภาษาไทย](../../th/concepts/event-contracts.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Architecture and contracts

## Can the notification service still read a message after the backend changes?

The two applications share event schemas and examples instead of importing each other’s implementation classes. Tests cover the JSON written by the producer and the fields expected by the consumer.

```mermaid
flowchart TD
    N0["Backend creates payment"] --> N1["Outbox payload"] --> N2["Validate schema"]
    N3["Shared examples"] --> N2
    N3 --> N4["Consumer deserialization"] --> N5["Check optional fields"]
```

## How the wallet implements it

[KafkaEventContractTest.java · L89–94](../../../backend/src/test/java/com/example/wallet/KafkaEventContractTest.java#L89-L94)

```java
TransferReversal reversal = reverseTransferUseCase.reverse(
        sender.id(), transfer.transferId(), "contract test", "contract-" + UUID.randomUUID(), "req");

assertValid("wallet.transfer.completed", outboxPayload("wallet.transfer.completed", transfer.transferId()));
assertValid("wallet.transfer.reversed", outboxPayload("wallet.transfer.reversed", reversal.id()));
assertValid("wallet.notification.requested", outboxPayload("wallet.notification.requested", recipient.id()));
```

The producer test examines payloads created during actual application operations. It also checks [invalid examples](../../../backend/src/test/java/com/example/wallet/KafkaEventContractTest.java#L108-L122), such as a monetary value changed from a formatted string into a JSON number.

[EventContractTest.java · L35–41](../../../notification-service/src/test/java/com/example/notification/adapter/in/kafka/EventContractTest.java#L35-L41)

```java
@Test
void shouldReadTheExamplesAndRelyOnRequiredFieldsOnly() throws Exception {
    // senderName is optional; without it the notification says "Someone".
    assertReadable("wallet.transfer.completed", NotificationConsumers.TransferCompleted.class, "senderName");
    assertReadable("wallet.notification.requested", NotificationConsumers.NotificationRequested.class);
    assertReadable("wallet.email.requested", NotificationConsumers.EmailRequested.class);
}
```

The consumer test reads the shared examples and exercises the required fields. The sender name can be absent, so the consumer must still handle the message when that optional field is missing.

## What to check

Compare [the event files](../../events) with the path filters for [backend CI](../../../.github/workflows/backend-ci.yml#L7-L17) and [notification CI](../../../.github/workflows/notification-ci.yml#L7-L17). Both run for event contract changes. Delivery retries and duplicate processing have separate tests.

---

Previous · [OpenAPI snapshots and TypeScript contracts](openapi-tests.md) · Next · [Angular TestBed and Vitest](vitest.md)
