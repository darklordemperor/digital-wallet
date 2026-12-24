package com.example.wallet.notification.api;

import java.util.UUID;

/** Puts a message in a user's in-app inbox, which the notification service keeps. */
public interface UserNotifier {

    /**
     * Does nothing if the user already has a notification with the same type and reference. Delivered
     * after the caller's transaction commits, and not at all if it rolls back.
     */
    void notifyOnce(UUID userId, String type, String title, String body, UUID referenceId);
}
