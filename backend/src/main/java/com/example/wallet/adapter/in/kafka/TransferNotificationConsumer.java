package com.example.wallet.adapter.in.kafka;

import com.example.wallet.adapter.in.web.SseNotificationHub;
import com.example.wallet.adapter.out.messaging.OutboxEventPublisher;
import com.example.wallet.application.port.out.ProcessedEventRepository;
import com.example.wallet.application.usecase.NotificationsUseCase;
import com.example.wallet.config.KafkaConfig;
import com.example.wallet.domain.model.Notification;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Stores a "money received" notification for the recipient and pushes it live over SSE. */
@Component
public class TransferNotificationConsumer {
    private static final Logger log = LoggerFactory.getLogger(TransferNotificationConsumer.class);

    static final String CONSUMER_GROUP = "wallet-notification-group";

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationsUseCase notificationsUseCase;
    private final SseNotificationHub notificationHub;
    private final ObjectMapper objectMapper;

    public TransferNotificationConsumer(
            ProcessedEventRepository processedEventRepository,
            NotificationsUseCase notificationsUseCase,
            SseNotificationHub notificationHub,
            ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.notificationsUseCase = notificationsUseCase;
        this.notificationHub = notificationHub;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTransferCompleted(ConsumerRecord<String, String> record) {
        log.info("Processing transfer notification from {}", record.topic());
        TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
        UUID eventId = resolveEventId(record, event.transferId());

        if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
            return;
        }

        Optional<Notification> stored = notificationsUseCase.transferReceived(
                event.toUserId(), event.fromUserId(), event.transferId(), event.amount(), event.currency());
        // Best effort: users who are offline see it in their inbox instead.
        stored.ifPresent(n -> notificationHub.sendToUser(
                event.toUserId(),
                "transfer-received",
                new LiveNotification(
                        n.id(), n.type(), n.title(), n.body(), event.amount(), event.currency(), n.createdAt())));
    }

    static UUID resolveEventId(ConsumerRecord<String, String> record, UUID fallbackId) {
        Header header = record.headers().lastHeader(OutboxEventPublisher.EVENT_ID_HEADER);
        if (header != null && header.value() != null) {
            return UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
        }
        return fallbackId;
    }

    /** SSE payload. No emails: the recipient may have been paid by account number or phone. */
    public record LiveNotification(
            UUID id, String type, String title, String body, BigDecimal amount, String currency, Instant createdAt) {}
}
