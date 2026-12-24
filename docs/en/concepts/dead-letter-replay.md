# Dead-letter inspection and replay

**English** · [ภาษาไทย](../../th/concepts/dead-letter-replay.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Retries and recovery

## Will replaying a failed notification send money twice?

The replay tool republishes a Kafka record to its original topic. It never calls the HTTP transfer endpoint. All subscribed groups can see the new record, including groups that processed it successfully before. Their stored event IDs protect the existing effects.

```mermaid
flowchart TD
    N0["Inspect metadata"] --> N1["Fix cause"] --> N2["Replay original event"] --> N3["All subscribed groups"]
    N3 --> N4["Already processed"] --> N5["Skip duplicate"]
    N3 --> N6["Previously failed"] --> N7["Try business action again"]
```

## How the wallet implements it

[DeadLetters.java · L115–122](../../../infra/kafka/DeadLetters.java#L115-L122)

```java
Set<String> sent = new HashSet<>();
for (ConsumerRecord<byte[], byte[]> record : records) {
    // Each group that failed left its own copy, but sending one reaches all groups.
    if (!sent.add(record.topic() + " " + eventKey(record))) {
        done(consumer, record);
        continue;
    }
    String original = record.topic().substring(0, record.topic().length() - SUFFIX.length());
```

The tool collapses multiple failed copies of an event within a replay run using the topic and [event key](../../../infra/kafka/DeadLetters.java#L137-L140). The in-memory set lasts for that invocation. Durable protection against duplicate effects belongs to each consumer.

[DeadLetters.java · L123–132](../../../infra/kafka/DeadLetters.java#L123-L132)

```java
// The same partition as before: the producer chooses it by the key.
ProducerRecord<byte[], byte[]> again = new ProducerRecord<>(original, record.key(), record.value());
for (Header header : record.headers()) {
    if (!header.key().startsWith(FAILURE_HEADERS)) {
        again.headers().add(header);
    }
}
producer.send(again).get(10, TimeUnit.SECONDS);
// Only now. If this fails, the event is sent twice, and the consumers skip the second one.
done(consumer, record);
```

The producer reuses the key and value and copies headers except prior failure metadata. It waits for send confirmation before [committing the recovery offset](../../../infra/kafka/DeadLetters.java#L142-L145). A crash between those steps can cause a second replay. The original offset and position in the stream are not restored.

## What to check

Read [the script options](../../../scripts/dead-letters.ps1#L21-L29) before taking action. List displays metadata. Replay republishes and Skip advances recovery progress without sending. Omitting a topic selects all matching topics. Both modifying actions affect waiting records and should follow diagnosis.

---

Previous · [Dead-letter topics and isolation](dead-letter-topics.md) · Next · [Kafka consumer lag](consumer-lag.md)
