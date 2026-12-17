package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.User;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    Optional<User> findByEmail(String normalizedEmail);

    Optional<User> findById(UUID id);

    User insert(String normalizedEmail, String passwordHash, String fullName);
}
