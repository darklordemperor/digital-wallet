package com.example.wallet.notification.api;

import java.util.UUID;

/**
 * Outgoing email, delivered by the notification service after the caller's transaction commits. That service is a mock
 * too: it stores the messages for the in-app Mailbox.
 */
public interface EmailSender {

    void send(UUID userId, String toEmail, String subject, String body);

    /**
     * Sent as a real email only, never shown in the in-app Mailbox: for links that open the account. There, somebody
     * holding a device that is signed in could use them to take the account over.
     */
    void sendOutside(UUID userId, String toEmail, String subject, String body);
}
