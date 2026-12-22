package com.example.wallet.notification.application.port.out;

import com.example.wallet.notification.domain.model.Notification;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository {

    /** Inserts unless a notification with the same user, type and reference exists; empty when it did. */
    Optional<Notification> insertIfAbsent(UUID userId, String type, String title, String body, UUID referenceId);

    List<Notification> findRecent(UUID userId, int limit);

    long countUnread(UUID userId);

    boolean markRead(UUID userId, UUID notificationId);

    int markAllRead(UUID userId);
}
