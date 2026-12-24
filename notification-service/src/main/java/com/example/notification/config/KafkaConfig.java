package com.example.notification.config;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.stream.Stream;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.TopicConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin.NewTopics;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    public static final String TRANSFER_COMPLETED_TOPIC = "wallet.transfer.completed";
    public static final String NOTIFICATION_REQUESTED_TOPIC = "wallet.notification.requested";
    public static final String EMAIL_REQUESTED_TOPIC = "wallet.email.requested";
    private static final String DEAD_LETTER_SUFFIX = ".DLT";

    /** The wallet declares its topics as well, so either side can start first. */
    @Bean
    NewTopics topics(@Value("${notification.kafka-replication-factor:1}") int replicas) {
        return new NewTopics(Stream.of(TRANSFER_COMPLETED_TOPIC, NOTIFICATION_REQUESTED_TOPIC, EMAIL_REQUESTED_TOPIC)
                .flatMap(name -> Stream.of(topic(name, replicas), topic(name + DEAD_LETTER_SUFFIX, replicas)))
                .toArray(NewTopic[]::new));
    }

    private static NewTopic topic(String name, int replicas) {
        // All but one replica must have an event before it counts as written: one broker can fail.
        TopicBuilder topic = TopicBuilder.name(name)
                .partitions(3)
                .replicas(replicas)
                .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(Math.max(1, replicas - 1)));
        if (name.startsWith(EMAIL_REQUESTED_TOPIC)) {
            // Emails can hold one-time codes, which are useless after minutes: do not keep them for a week.
            topic.config(
                    TopicConfig.RETENTION_MS_CONFIG,
                    String.valueOf(Duration.ofDays(1).toMillis()));
        }
        return topic.build();
    }

    /** Initial attempt and two retries, 500 ms apart, then the dead letter topic; counts every record sent there. */
    @Bean
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate, MeterRegistry meterRegistry) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, record.partition()));
        return new DefaultErrorHandler(
                (record, ex) -> {
                    recoverer.accept(record, ex);
                    // Without the exception's message, which can quote the event.
                    log.error(
                            "Event moved to the dead letter topic of {}, partition {}, offset {}: {}",
                            record.topic(),
                            record.partition(),
                            record.offset(),
                            NestedExceptionUtils.getMostSpecificCause(ex)
                                    .getClass()
                                    .getSimpleName());
                    meterRegistry
                            .counter("wallet.kafka.dlt.records", "topic", record.topic())
                            .increment();
                },
                new FixedBackOff(500L, 2L));
    }
}
