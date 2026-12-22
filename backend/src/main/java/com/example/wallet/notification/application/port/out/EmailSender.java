package com.example.wallet.notification.application.port.out;

import java.util.UUID;

/** Outgoing email. The only implementation is a mock that stores messages for the in-app Mailbox. */
public interface EmailSender {

    void send(UUID userId, String toEmail, String subject, String body);
}
