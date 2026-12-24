package com.example.notification.application;

import com.example.notification.application.port.NotificationRepository;
import com.example.notification.domain.Notification;
import com.example.notification.domain.NotificationNotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationsUseCase {

    public static final int MAX_LIST = 50;

    private final NotificationRepository notificationRepository;

    public NotificationsUseCase(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Records "money received" for the recipient. Names the sender by full name, never by email: the sender may have
     * paid to a bank account or phone number without sharing their email. Empty if already recorded (replay).
     */
    @Transactional
    public Optional<Notification> transferReceived(
            UUID recipientUserId, String senderName, UUID transferId, BigDecimal amount, String currency) {
        String sender = senderName == null || senderName.isBlank() ? "Someone" : senderName;
        String body = sender + " sent you "
                + amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " " + currency + ".";
        String trimmedBody = body.length() > 255 ? body.substring(0, 255) : body;
        return notificationRepository.insertIfAbsent(
                recipientUserId, Notification.TRANSFER_RECEIVED, "Money received", trimmedBody, transferId);
    }

    /** Does nothing if the user already has a notification with the same type and reference. */
    @Transactional
    public void notifyOnce(UUID userId, String type, String title, String body, UUID referenceId) {
        notificationRepository.insertIfAbsent(userId, type, title, body, referenceId);
    }

    @Transactional(readOnly = true)
    public List<Notification> recent(UUID userId, int limit) {
        return notificationRepository.findRecent(userId, Math.clamp(limit, 1, MAX_LIST));
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countUnread(userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        if (!notificationRepository.markRead(userId, notificationId)) {
            throw new NotificationNotFoundException();
        }
    }

    @Transactional
    public int markAllRead(UUID userId) {
        return notificationRepository.markAllRead(userId);
    }
}
