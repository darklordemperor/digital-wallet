package com.example.wallet.notification.api;

import java.util.UUID;

/**
 * Outgoing email, delivered by the notification service after the caller's transaction commits. That service is a mock
 * too: it stores the messages for the in-app Mailbox.
 */
public interface EmailSender {

    void send(UUID userId, String toEmail, String subject, String body);
}
