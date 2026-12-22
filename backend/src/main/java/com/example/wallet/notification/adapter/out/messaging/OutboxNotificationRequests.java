package com.example.wallet.notification.adapter.out.messaging;

import static com.example.wallet.shared.application.usecase.JsonText.escape;

import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.notification.api.UserNotifier;
import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.config.KafkaConfig;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Asks the notification service to deliver messages. The request is an outbox row in the caller's transaction, so it is
 * sent if and only if the caller commits, and it waits here while the service is down. Rows are keyed by user, which
 * keeps one user's messages in order.
 */
@Component
public class OutboxNotificationRequests implements UserNotifier, EmailSender {

    private static final String AGGREGATE_TYPE = "USER";

    private final OutboxEventRepository outboxEventRepository;

    public OutboxNotificationRequests(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Override
    public void notifyOnce(UUID userId, String type, String title, String body, UUID referenceId) {
        String payload = "{\"userId\":\"" + userId
                + "\",\"type\":\"" + escape(type)
                + "\",\"title\":\"" + escape(title)
                + "\",\"body\":\"" + escape(body)
                + "\",\"referenceId\":\"" + referenceId + "\"}";
        outboxEventRepository.insert(AGGREGATE_TYPE, userId, KafkaConfig.NOTIFICATION_REQUESTED_TOPIC, payload);
    }

    @Override
    public void send(UUID userId, String toEmail, String subject, String body) {
        String payload = "{\"userId\":\"" + userId
                + "\",\"toEmail\":\"" + escape(toEmail)
                + "\",\"subject\":\"" + escape(subject)
                + "\",\"body\":\"" + escape(body) + "\"}";
        outboxEventRepository.insert(AGGREGATE_TYPE, userId, KafkaConfig.EMAIL_REQUESTED_TOPIC, payload);
    }
}
