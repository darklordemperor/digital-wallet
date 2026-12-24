# Event schema evolution

**English** · [ภาษาไทย](../../th/concepts/event-schema-evolution.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## Can a newer inbox still display an older transfer?

Old records may still be in Kafka when a new consumer starts. The transfer example includes a sender name, but earlier events may lack it. The service must display a useful message in both cases.

```mermaid
flowchart TD
    N0["Older payload without name"] --> N1["Generic sender message"]
    N2["Newer payload with name"] --> N3["Named sender message"]
    N1 --> N4["Recipient inbox"]
    N3 --> N4
```

## How the wallet implements it

[wallet.transfer.completed.v1.schema.json · L7–16](../../events/wallet.transfer.completed.v1.schema.json#L7-L16)

```json
"additionalProperties": false,
"required": ["transferId", "fromWalletId", "toWalletId", "fromUserId", "toUserId", "senderEmail", "recipientEmail", "amount", "currency", "occurredAt"],
"properties": {
  "transferId": { "$ref": "#/$defs/uuid" },
  "fromWalletId": { "$ref": "#/$defs/uuid" },
  "toWalletId": { "$ref": "#/$defs/uuid" },
  "fromUserId": { "$ref": "#/$defs/uuid" },
  "toUserId": { "$ref": "#/$defs/uuid" },
  "senderEmail": { "type": "string", "minLength": 3, "maxLength": 254 },
  "senderName": { "description": "Full name for the recipient's notification. Optional: events before the notification service do not have it.", "type": "string", "maxLength": 200 },
```

The required list omits `senderName`. The schema still defines the field and rejects undeclared properties. A strict validator using an older schema could reject a newly added field. Update the shared contract and check both readers before depending on an addition.

[NotificationServiceIntegrationTest.java · L116–129](../../../notification-service/src/test/java/com/example/notification/NotificationServiceIntegrationTest.java#L116-L129)

```java
UUID eventId = UUID.randomUUID();
String event = transferCompleted(user, "\"senderName\":\"Alice Sender\",");
send(TRANSFER_COMPLETED, eventId, event);
send(TRANSFER_COMPLETED, eventId, event);
// Same user, so same partition: once this one is there, both copies above were handled.
send(TRANSFER_COMPLETED, UUID.randomUUID(), transferCompleted(user, ""));

waitUntil(() -> count("notifications", user) >= 2);
mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, bearer(user)))
        .andExpect(jsonPath("$", hasSize(2)))
        .andExpect(jsonPath("$[0].body").value("Someone sent you 320.00 THB."))
        .andExpect(jsonPath("$[1].title").value("Money received"))
        .andExpect(jsonPath("$[1].body").value("Alice Sender sent you 320.00 THB."))
        .andExpect(jsonPath("$[1].read").value(false));
```

The test sends a named event twice with the same event ID, then a distinct event without the name. It expects two inbox entries, including a generic message for the older shape. This checks compatibility and duplicate handling together.

## What to check

Open [the sample payload](../../events/examples/wallet.transfer.completed.v1.json) and compare it with the required list. The repository calls for a new topic version when removing, renaming or changing the type of an existing field. See [contract tests](event-contracts.md).

---

Previous · [Record keys, event IDs and offsets](kafka-event-identity.md) · Next · [Event ordering across topics](event-ordering.md)
