package com.example.notification.application.port;

import com.example.notification.domain.MockEmail;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MockMailboxRepository {

    void store(UUID userId, String toEmail, String subject, String body);

    List<MockEmail> findRecent(UUID userId, int limit);

    /** Deletes at most {@code limit} emails created before {@code cutoff}. */
    int deleteCreatedBefore(Instant cutoff, int limit);
}
