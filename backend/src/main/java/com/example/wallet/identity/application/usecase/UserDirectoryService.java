package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.identity.domain.model.UserProfile;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Gives other modules the user's public fields only. */
@Service
public class UserDirectoryService implements UserDirectory {

    private final UserRepository userRepository;

    public UserDirectoryService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Optional<UserAccount> findById(UUID userId) {
        return userRepository.findById(userId).map(UserDirectoryService::toAccount);
    }

    @Override
    public Map<UUID, UserAccount> findByIds(Collection<UUID> userIds) {
        return userRepository.findByIds(userIds).stream()
                .collect(Collectors.toMap(User::id, UserDirectoryService::toAccount));
    }

    @Override
    public Optional<UserAccount> findByEmail(String normalizedEmail) {
        return userRepository.findByEmail(normalizedEmail).map(UserDirectoryService::toAccount);
    }

    @Override
    public Optional<String> findAvatarUrl(UUID userId) {
        return userRepository.findProfileById(userId).map(UserProfile::avatarUrl);
    }

    private static UserAccount toAccount(User user) {
        return new UserAccount(user.id(), user.email(), user.fullName());
    }
}
