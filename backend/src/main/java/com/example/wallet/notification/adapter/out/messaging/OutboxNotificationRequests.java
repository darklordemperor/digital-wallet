package com.example.wallet.notification.adapter.out.messaging;

import static com.example.wallet.shared.application.usecase.JsonText.escape;

import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.notification.api.UserNotifier;
import com.example.wallet.shared.adapter.out.crypto.AesGcm;
import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.config.KafkaConfig;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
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
    private final AesGcm emailCipher;

    public OutboxNotificationRequests(
            OutboxEventRepository outboxEventRepository,
            @Value("${wallet.messages.encryption-key:}") String messageEncryptionKey) {
        this.outboxEventRepository = outboxEventRepository;
        this.emailCipher = new AesGcm(decode(messageEncryptionKey));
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
        String email = "{\"toEmail\":\"" + escape(toEmail)
                + "\",\"subject\":\"" + escape(subject)
                + "\",\"body\":\"" + escape(body) + "\"}";
        // One-time codes must not be readable in the outbox, its backups or Kafka. Bound to the user it is for.
        String content = emailCipher.encrypt(
                email.getBytes(StandardCharsets.UTF_8), userId.toString().getBytes(StandardCharsets.UTF_8));
        String payload = "{\"userId\":\"" + userId + "\",\"content\":\"" + content + "\"}";
        outboxEventRepository.insert(AGGREGATE_TYPE, userId, KafkaConfig.EMAIL_REQUESTED_TOPIC, payload);
    }

    private static byte[] decode(String key) {
        try {
            byte[] raw = Base64.getDecoder().decode(key.trim());
            if (raw.length == 32) {
                return raw;
            }
        } catch (IllegalArgumentException ex) {
            // Same message below, without quoting the key.
        }
        throw new IllegalStateException(
                "wallet.messages.encryption-key (MESSAGE_ENCRYPTION_KEY) must be base64 of 32 bytes");
    }
}
