package com.example.wallet.payment.application.usecase;

import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.payment.application.port.out.CardTopupIntentRepository;
import com.example.wallet.payment.domain.model.CardTopupIntent;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads one card top-up of its owner. */
@Service
public class GetCardTopupUseCase {

    private final UserDirectory userDirectory;
    private final CardTopupIntentRepository intentRepository;

    public GetCardTopupUseCase(UserDirectory userDirectory, CardTopupIntentRepository intentRepository) {
        this.userDirectory = userDirectory;
        this.intentRepository = intentRepository;
    }

    @Transactional(readOnly = true)
    public IntentView execute(UUID userId, UUID intentId) {
        UserAccount user = userDirectory
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        CardTopupIntent intent = intentRepository
                .findByIdAndUserId(intentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("TOPUP_INTENT_NOT_FOUND", "Top-up intent not found."));
        return IntentView.of(intent, user.email(), null);
    }
}
