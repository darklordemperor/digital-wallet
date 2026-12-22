package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.MockEmail;
import java.util.List;
import java.util.UUID;

public interface MockMailboxRepository {

    List<MockEmail> findRecent(UUID userId, int limit);
}
