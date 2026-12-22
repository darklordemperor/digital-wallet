package com.example.wallet.notification.api;

import java.util.UUID;

/** Puts a message in a user's in-app inbox. */
public interface UserNotifier {

    /**
     * Does nothing if the user already has a notification with the same type and reference. Joins the caller's
     * transaction.
     */
    void notifyOnce(UUID userId, String type, String title, String body, UUID referenceId);
}
