package com.example.wallet.transfer.application.usecase;

import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.transfer.api.TransferConfirmation;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TransferConfirmationService implements TransferConfirmation {

    private final TransferOtpService otpService;
    private final DailyTransferLimitPolicy limitPolicy;

    public TransferConfirmationService(TransferOtpService otpService, DailyTransferLimitPolicy limitPolicy) {
        this.otpService = otpService;
        this.limitPolicy = limitPolicy;
    }

    @Override
    public OtpRequest requestFor(UUID userId, RecipientRef recipient, String display, BigDecimal amount) {
        return otpService.issue(userId, recipient, display, amount);
    }

    @Override
    public void authorizeOutgoing(
            UUID userId, UUID walletId, RecipientRef recipient, BigDecimal amount, UUID challengeId, String otp) {
        limitPolicy.check(walletId, amount);
        otpService.authorize(userId, recipient, amount, challengeId, otp);
    }
}
