package com.example.wallet.adapter.in.kafka;

import com.example.wallet.adapter.in.web.SseNotificationHub;
import com.example.wallet.adapter.out.messaging.OutboxEventPublisher;
import com.example.wallet.application.port.out.ProcessedEventRepository;
import com.example.wallet.config.KafkaConfig;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
public class TransferNotificationConsumer {

    static final String CONSUMER_GROUP = "wallet-notification-group";

    private final ProcessedEventRepository processedEventRepository;
    private final SseNotificationHub notificationHub;
    private final ObjectMapper objectMapper;

    public TransferNotificationConsumer(
            ProcessedEventRepository processedEventRepository,
            SseNotificationHub notificationHub,
            ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.notificationHub = notificationHub;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTransferCompleted(ConsumerRecord<String, String> record) {
        TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
        UUID eventId = resolveEventId(record, event.transferId());

        if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
            return;
        }

        notificationHub.sendToUser(event.toUserId(), "transfer-received", event);
    }

    static UUID resolveEventId(ConsumerRecord<String, String> record, UUID fallbackId) {
        Header header = record.headers().lastHeader(OutboxEventPublisher.EVENT_ID_HEADER);
        if (header != null && header.value() != null) {
            return UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
        }
        return fallbackId;
    }
}
