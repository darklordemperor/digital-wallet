package com.example.wallet.recipient.application.usecase;

import com.example.wallet.recipient.api.InvalidRecipientException;
import com.example.wallet.recipient.api.RecipientLimitException;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.api.ResolvedRecipient;
import com.example.wallet.recipient.api.SelfTransferNotAllowedException;
import com.example.wallet.recipient.application.port.out.SavedRecipientRepository;
import com.example.wallet.recipient.domain.model.RecipientPreview;
import com.example.wallet.recipient.domain.model.SavedRecipient;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Recipient lookup before a transfer, and the caller's saved recipients (address book). */
@Service
public class RecipientsUseCase {

    public static final int MAX_SAVED_RECIPIENTS = 50;

    private final RecipientDirectoryService recipientDirectory;
    private final SavedRecipientRepository savedRecipientRepository;

    public RecipientsUseCase(
            RecipientDirectoryService recipientDirectory, SavedRecipientRepository savedRecipientRepository) {
        this.recipientDirectory = recipientDirectory;
        this.savedRecipientRepository = savedRecipientRepository;
    }

    /** Shows the masked name of whoever owns the alias so the sender can check it before paying. */
    @Transactional(readOnly = true)
    public RecipientPreview lookup(UUID callerUserId, RecipientRef.Type type, String bankCode, String value) {
        requireAlias(type);
        ResolvedRecipient recipient = recipientDirectory.resolve(recipientDirectory.normalize(type, bankCode, value));
        if (recipient.user().id().equals(callerUserId)) {
            throw new SelfTransferNotAllowedException();
        }
        return recipientDirectory.preview(recipient);
    }

    @Transactional(readOnly = true)
    public List<SavedRecipient> listSaved(UUID ownerUserId) {
        return savedRecipientRepository.findByOwner(ownerUserId);
    }

    /** Autocomplete over the caller's own address book (bounded, owner-scoped). */
    @Transactional(readOnly = true)
    public List<SavedRecipient> searchSaved(UUID ownerUserId, String query, String bankCode, int limit) {
        if (query != null && query.length() > 60) {
            throw new InvalidInputException("query must be at most 60 characters");
        }
        if (bankCode != null && !bankCode.isBlank() && !bankCode.strip().matches("\\d{3}")) {
            throw new InvalidInputException("bankCode must be 3 digits");
        }
        return savedRecipientRepository.search(ownerUserId, query, bankCode, Math.clamp(limit, 1, 20));
    }

    /** Saving an alias that is already in the list just renames it. */
    @Transactional
    public SavedRecipient save(
            UUID ownerUserId, RecipientRef.Type type, String bankCode, String value, String nickname) {
        requireAlias(type);
        RecipientRef ref = recipientDirectory.normalize(type, bankCode, value);
        String trimmedNickname = nickname == null ? "" : nickname.trim();
        if (trimmedNickname.isEmpty()) {
            throw new InvalidRecipientException("A nickname is required.");
        }
        boolean exists = savedRecipientRepository.findByOwner(ownerUserId).stream()
                .anyMatch(s -> s.ref().equals(ref));
        if (!exists && savedRecipientRepository.countByOwner(ownerUserId) >= MAX_SAVED_RECIPIENTS) {
            throw new RecipientLimitException(
                    "SAVED_RECIPIENT_LIMIT_REACHED", "You can save at most " + MAX_SAVED_RECIPIENTS + " recipients.");
        }
        return savedRecipientRepository.upsert(ownerUserId, ref, trimmedNickname);
    }

    @Transactional
    public void deleteSaved(UUID ownerUserId, UUID id) {
        if (!savedRecipientRepository.delete(ownerUserId, id)) {
            throw new ResourceNotFoundException("SAVED_RECIPIENT_NOT_FOUND", "Saved recipient not found.");
        }
    }

    public String display(RecipientRef ref) {
        return recipientDirectory.display(ref);
    }

    private static void requireAlias(RecipientRef.Type type) {
        if (type == RecipientRef.Type.EMAIL) {
            throw new InvalidRecipientException("Use a PromptPay phone number or a bank account.");
        }
    }
}
