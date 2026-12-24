package com.example.wallet.shared.config;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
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
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableScheduling
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    public static final String TRANSFER_COMPLETED_TOPIC = "wallet.transfer.completed";
    public static final String TRANSFER_COMPLETED_DLT = "wallet.transfer.completed.DLT";
    public static final String TRANSFER_REVERSED_TOPIC = "wallet.transfer.reversed";
    public static final String TRANSFER_REVERSED_DLT = "wallet.transfer.reversed.DLT";

    /** Consumed by the notification service, which declares these and their dead letter topics as well. */
    public static final String NOTIFICATION_REQUESTED_TOPIC = "wallet.notification.requested";

    public static final String EMAIL_REQUESTED_TOPIC = "wallet.email.requested";

    @Bean
    NewTopics topics(@Value("${wallet.kafka.replication-factor:1}") int replicas) {
        return new NewTopics(
                topic(NOTIFICATION_REQUESTED_TOPIC, replicas).build(),
                // Emails can hold one-time codes, which are useless after minutes: do not keep them for a week.
                topic(EMAIL_REQUESTED_TOPIC, replicas)
                        .config(
                                TopicConfig.RETENTION_MS_CONFIG,
                                String.valueOf(Duration.ofDays(1).toMillis()))
                        .build(),
                topic(TRANSFER_COMPLETED_TOPIC, replicas).build(),
                topic(TRANSFER_COMPLETED_DLT, replicas).build(),
                topic(TRANSFER_REVERSED_TOPIC, replicas).build(),
                topic(TRANSFER_REVERSED_DLT, replicas).build());
    }

    /**
     * The producer waits for all replicas that are in sync (acks=all). Requiring all but one of them means: one broker
     * can fail without stopping anything, and a confirmed event is on at least two disks. With fewer, writing fails and
     * the events wait in the outbox.
     */
    private static TopicBuilder topic(String name, int replicas) {
        return TopicBuilder.name(name)
                .partitions(3)
                .replicas(replicas)
                .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(Math.max(1, replicas - 1)));
    }

    @Bean
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate, MeterRegistry meterRegistry) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        // Initial attempt + 2 retries (500ms apart) before routing to DLT; count every dead-lettered record.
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
