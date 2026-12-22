package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.UserProfile;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ManageProfileUseCase {

    private static final int MAX_AVATAR_LENGTH = 150_000;
    private static final List<String> ALLOWED_AVATAR_PREFIXES =
            List.of("data:image/png;base64,", "data:image/jpeg;base64,", "data:image/webp;base64,");

    private final UserRepository userRepository;
    private final AuditTrail auditTrail;

    public ManageProfileUseCase(UserRepository userRepository, AuditTrail auditTrail) {
        this.userRepository = userRepository;
        this.auditTrail = auditTrail;
    }

    @Transactional(readOnly = true)
    public UserProfile get(UUID userId) {
        return userRepository
                .findProfileById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }

    @Transactional
    public UserProfile update(
            UUID userId,
            String rawFirstName,
            String rawLastName,
            String rawNickname,
            String rawAvatarUrl,
            String requestId) {
        if (userRepository.findProfileById(userId).isEmpty()) {
            throw new ResourceNotFoundException("USER_NOT_FOUND", "User not found");
        }
        String firstName = normalizeRequired(rawFirstName, "First name is required");
        String lastName = normalizeOptional(rawLastName);
        String nickname = normalizeOptional(rawNickname);
        String avatarUrl = normalizeAvatar(rawAvatarUrl);
        String fullName = lastName == null ? firstName : firstName + " " + lastName;

        UserProfile updated = userRepository.updateProfile(userId, firstName, lastName, nickname, fullName, avatarUrl);
        auditTrail.record(new AuditLog(userId, "PROFILE_UPDATED", "USER", userId, requestId, "{}"));
        return updated;
    }

    private static String normalizeRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException(message);
        }
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String normalizeAvatar(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_AVATAR_LENGTH) {
            throw new InvalidInputException("Profile image is too large");
        }
        boolean allowed = ALLOWED_AVATAR_PREFIXES.stream().anyMatch(trimmed::startsWith);
        if (!allowed) {
            throw new InvalidInputException("Profile image must be a PNG, JPEG, or WebP image");
        }
        return trimmed;
    }
}
