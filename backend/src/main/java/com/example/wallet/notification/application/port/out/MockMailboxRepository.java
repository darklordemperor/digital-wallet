package com.example.wallet.notification.application.port.out;

import com.example.wallet.notification.domain.model.MockEmail;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MockMailboxRepository {

    List<MockEmail> findRecent(UUID userId, int limit);

    /** Deletes at most {@code limit} emails created before {@code cutoff}. */
    int deleteCreatedBefore(Instant cutoff, int limit);
}
