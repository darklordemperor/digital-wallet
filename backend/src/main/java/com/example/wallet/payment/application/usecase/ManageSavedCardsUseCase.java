package com.example.wallet.payment.application.usecase;

import com.example.wallet.payment.application.port.out.SavedCardRepository;
import com.example.wallet.payment.domain.model.SavedCard;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The masked cards a user keeps for later top-ups. */
@Service
public class ManageSavedCardsUseCase {

    private final SavedCardRepository savedCardRepository;

    public ManageSavedCardsUseCase(SavedCardRepository savedCardRepository) {
        this.savedCardRepository = savedCardRepository;
    }

    @Transactional(readOnly = true)
    public List<SavedCard> list(UUID userId) {
        return savedCardRepository.findByUserId(userId);
    }

    @Transactional
    public void delete(UUID userId, UUID cardId) {
        if (!savedCardRepository.delete(cardId, userId)) {
            throw new ResourceNotFoundException("CARD_NOT_FOUND", "Saved card not found.");
        }
    }
}
