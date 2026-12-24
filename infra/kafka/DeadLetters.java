import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.slf4j.LoggerFactory;

/**
 * Shows the events in the dead letter topics, and sends them to their topic again. Run it with scripts/dead-letters.ps1.
 *
 * <p>The offsets of the group {@code wallet-dead-letters} mark what was dealt with, so a second run does not repeat
 * the first. Keys and contents are never printed: they can hold personal data.
 */
public class DeadLetters {

    private static final String GROUP = "wallet-dead-letters";
    private static final String EVENT_ID = "X-Event-Id";
    private static final String SUFFIX = ".DLT";
    /** Added by Spring Kafka when it moved the event. They would only confuse the next failure. */
    private static final String FAILURE_HEADERS = "kafka_dlt-";

    public static void main(String[] args) throws Exception {
        silenceMissingLogger();
        String action = args[0];
        String servers = args[1];
        String topic = args.length > 2 ? args[2] : "";

        Properties consumerSettings = new Properties();
        consumerSettings.put("bootstrap.servers", servers);
        consumerSettings.put("group.id", GROUP);
        consumerSettings.put("enable.auto.commit", "false");
        consumerSettings.put("max.poll.records", "100");
        try (KafkaConsumer<byte[], byte[]> consumer = new KafkaConsumer<>(
                consumerSettings, new ByteArrayDeserializer(), new ByteArrayDeserializer())) {
            List<TopicPartition> partitions = consumer.listTopics().entrySet().stream()
                    .filter(entry -> entry.getKey().endsWith(SUFFIX))
                    .filter(entry -> topic.isEmpty() || entry.getKey().equals(topic + SUFFIX))
                    .flatMap(entry -> entry.getValue().stream())
                    .map(info -> new TopicPartition(info.topic(), info.partition()))
                    .toList();
            if (partitions.isEmpty()) {
                System.out.println("No dead letter topic" + (topic.isEmpty() ? "" : " for " + topic));
                return;
            }
            List<ConsumerRecord<byte[], byte[]>> waiting = read(consumer, partitions);
            switch (action) {
                case "list" -> waiting.forEach(DeadLetters::print);
                case "replay" -> replay(servers, consumer, waiting);
                case "skip" -> waiting.forEach(record -> done(consumer, record));
                default -> throw new IllegalArgumentException(action);
            }
            Map<String, Long> byTopic = waiting.stream()
                    .collect(Collectors.groupingBy(ConsumerRecord::topic, TreeMap::new, Collectors.counting()));
            System.out.println(action + ": " + waiting.size() + " event(s) " + byTopic);
        }
    }

    /** Kafka's library complains on every start that there is no logger. Its errors are exceptions here anyway. */
    private static void silenceMissingLogger() {
        PrintStream err = System.err;
        System.setErr(new PrintStream(OutputStream.nullOutputStream()));
        LoggerFactory.getLogger(DeadLetters.class);
        System.setErr(err);
    }

    /** Everything up to the current end of the topics, from where the last replay or skip stopped. */
    private static List<ConsumerRecord<byte[], byte[]>> read(
            KafkaConsumer<byte[], byte[]> consumer, List<TopicPartition> partitions) {
        consumer.assign(partitions);
        Map<TopicPartition, Long> ends = consumer.endOffsets(partitions);
        Map<TopicPartition, Long> starts = consumer.beginningOffsets(partitions);
        Map<TopicPartition, OffsetAndMetadata> committed = consumer.committed(new HashSet<>(partitions));
        for (TopicPartition partition : partitions) {
            OffsetAndMetadata mark = committed.get(partition);
            // Kafka may have deleted events after the mark in the meantime.
            consumer.seek(partition, Math.max(starts.get(partition), mark == null ? 0 : mark.offset()));
        }
        List<ConsumerRecord<byte[], byte[]>> records = new ArrayList<>();
        while (partitions.stream().anyMatch(p -> consumer.position(p) < ends.get(p))) {
            for (ConsumerRecord<byte[], byte[]> record : consumer.poll(Duration.ofSeconds(1))) {
                if (record.offset() < ends.get(new TopicPartition(record.topic(), record.partition()))) {
                    records.add(record);
                }
            }
        }
        return records;
    }

    private static void replay(
            String servers, KafkaConsumer<byte[], byte[]> consumer, List<ConsumerRecord<byte[], byte[]>> records)
            throws Exception {
        Properties settings = new Properties();
        settings.put("bootstrap.servers", servers);
        settings.put("acks", "all");
        try (KafkaProducer<byte[], byte[]> producer =
                new KafkaProducer<>(settings, new ByteArraySerializer(), new ByteArraySerializer())) {
            Set<String> sent = new HashSet<>();
            for (ConsumerRecord<byte[], byte[]> record : records) {
                // Each group that failed left its own copy, but sending one reaches all groups.
                if (!sent.add(record.topic() + " " + eventKey(record))) {
                    done(consumer, record);
                    continue;
                }
                String original = record.topic().substring(0, record.topic().length() - SUFFIX.length());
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
            }
        }
    }

    private static String eventKey(ConsumerRecord<byte[], byte[]> record) {
        String id = header(record, EVENT_ID);
        return id.equals("-") ? record.partition() + "@" + record.offset() : id;
    }

    private static void done(KafkaConsumer<byte[], byte[]> consumer, ConsumerRecord<byte[], byte[]> record) {
        consumer.commitSync(Map.of(
                new TopicPartition(record.topic(), record.partition()), new OffsetAndMetadata(record.offset() + 1)));
    }

    private static void print(ConsumerRecord<byte[], byte[]> record) {
        System.out.printf(
                "%s  %s-%d@%d%n    event %s, group %s%n    %s, caused by %s%n",
                Instant.ofEpochMilli(record.timestamp()),
                record.topic(),
                record.partition(),
                record.offset(),
                header(record, EVENT_ID),
                header(record, "kafka_dlt-original-consumer-group"),
                header(record, "kafka_dlt-exception-fqcn"),
                header(record, "kafka_dlt-exception-cause-fqcn"));
    }

    private static String header(ConsumerRecord<byte[], byte[]> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? "-" : new String(header.value(), StandardCharsets.UTF_8);
    }
}
