package com.example.notification.adapter.in.kafka;

import com.example.notification.adapter.in.web.LiveUpdates.LiveUpdate;
import com.example.notification.application.NotificationsUseCase;
import com.example.notification.application.port.MockMailboxRepository;
import com.example.notification.application.port.OutsideMail;
import com.example.notification.application.port.ProcessedEventRepository;
import com.example.notification.config.KafkaConfig;
import com.example.notification.domain.Notification;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Everything this service learns from the wallet. Kafka delivers at least once, so each event id is stored in the same
 * transaction as its effect and a second delivery does nothing.
 */
@Component
public class NotificationConsumers {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumers.class);
    /** The group of the consumer in the old module: this service goes on from the offsets it left. */
    static final String CONSUMER_GROUP = "wallet-notification-group";

    static final String EVENT_ID_HEADER = "X-Event-Id";

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationsUseCase notificationsUseCase;
    private final MockMailboxRepository mailbox;
    private final OutsideMail outsideMail;
    private final ApplicationEventPublisher events;
    private final EmailCipher emailCipher;
    private final ObjectMapper objectMapper;

    public NotificationConsumers(
            ProcessedEventRepository processedEventRepository,
            NotificationsUseCase notificationsUseCase,
            MockMailboxRepository mailbox,
            OutsideMail outsideMail,
            ApplicationEventPublisher events,
            EmailCipher emailCipher,
            ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.notificationsUseCase = notificationsUseCase;
        this.mailbox = mailbox;
        this.outsideMail = outsideMail;
        this.events = events;
        this.emailCipher = emailCipher;
        this.objectMapper = objectMapper;
    }

    /** Stores a "money received" notification for the recipient and pushes it live over SSE. */
    @KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTransferCompleted(ConsumerRecord<String, String> record) {
        log.info("Processing transfer notification from {}", record.topic());
        TransferCompleted event = objectMapper.readValue(record.value(), TransferCompleted.class);
        if (!isNew(record, event.transferId())) {
            return;
        }
        // Best effort: users who are offline see it in their inbox instead.
        notificationsUseCase
                .transferReceived(
                        event.toUserId(), event.senderName(), event.transferId(), event.amount(), event.currency())
                .ifPresent(n -> events.publishEvent(
                        new LiveUpdate(event.toUserId(), "transfer-received", LiveNotification.from(n, event))));
    }

    @KafkaListener(topics = KafkaConfig.NOTIFICATION_REQUESTED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onNotificationRequested(ConsumerRecord<String, String> record) {
        NotificationRequested event = objectMapper.readValue(record.value(), NotificationRequested.class);
        if (isNew(record, null)) {
            notificationsUseCase.notifyOnce(
                    event.userId(), event.type(), event.title(), event.body(), event.referenceId());
        }
    }

    @KafkaListener(topics = KafkaConfig.EMAIL_REQUESTED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onEmailRequested(ConsumerRecord<String, String> record) {
        EmailRequested event = objectMapper.readValue(record.value(), EmailRequested.class);
        if (isNew(record, null)) {
            Email email = objectMapper.readValue(emailCipher.decrypt(event.userId(), event.content()), Email.class);
            if (Boolean.TRUE.equals(email.outside())) {
                // SMTP knows no transactions. If the commit fails after this, the user gets the email twice.
                outsideMail.send(email.toEmail(), email.subject(), email.body());
            } else {
                mailbox.store(event.userId(), email.toEmail(), email.subject(), email.body());
            }
        }
    }

    private boolean isNew(ConsumerRecord<String, String> record, UUID fallbackId) {
        Header header = record.headers().lastHeader(EVENT_ID_HEADER);
        UUID eventId = header == null || header.value() == null
                ? fallbackId
                : UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
        if (eventId == null) {
            throw new IllegalArgumentException("Record on " + record.topic() + " has no " + EVENT_ID_HEADER);
        }
        return processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId);
    }

    /** The fields this service needs from {@code docs/events/wallet.transfer.completed.v1.schema.json}. */
    record TransferCompleted(UUID transferId, UUID toUserId, String senderName, BigDecimal amount, String currency) {}

    record NotificationRequested(UUID userId, String type, String title, String body, UUID referenceId) {}

    record EmailRequested(UUID userId, String content) {}

    /** @param outside true: only as a real email; missing in emails of the previous version of the wallet */
    record Email(String toEmail, String subject, String body, Boolean outside) {}

    /** SSE payload. No emails: the recipient may have been paid by account number or phone. */
    record LiveNotification(
            UUID id, String type, String title, String body, BigDecimal amount, String currency, Instant createdAt) {

        static LiveNotification from(Notification n, TransferCompleted event) {
            return new LiveNotification(
                    n.id(), n.type(), n.title(), n.body(), event.amount(), event.currency(), n.createdAt());
        }
    }
}
