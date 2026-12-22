package com.example.wallet.notification.application.usecase;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.notification.application.port.out.NotificationRepository;
import com.example.wallet.notification.domain.model.Notification;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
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
    private final UserRepository userRepository;

    public NotificationsUseCase(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /**
     * Records "money received" for the recipient. Names the sender by full name, never by email: the sender may have
     * paid to a bank account or phone number without sharing their email. Empty if already recorded (replay).
     */
    @Transactional
    public Optional<Notification> transferReceived(
            UUID recipientUserId, UUID senderUserId, UUID transferId, BigDecimal amount, String currency) {
        String sender =
                userRepository.findById(senderUserId).map(User::fullName).orElse("Someone");
        String body = sender + " sent you "
                + amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " " + currency + ".";
        String trimmedBody = body.length() > 255 ? body.substring(0, 255) : body;
        return notificationRepository.insertIfAbsent(
                recipientUserId, Notification.TRANSFER_RECEIVED, "Money received", trimmedBody, transferId);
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
            throw new ResourceNotFoundException("NOTIFICATION_NOT_FOUND", "Notification not found.");
        }
    }

    @Transactional
    public int markAllRead(UUID userId) {
        return notificationRepository.markAllRead(userId);
    }
}
