package com.example.wallet.transfer.api;

import com.example.wallet.recipient.api.RecipientRef;
import java.math.BigDecimal;
import java.util.UUID;

/** The checks before money leaves a wallet: daily limit and one-time code. For modules that send it elsewhere. */
public interface TransferConfirmation {

    /** Sends a code for a recipient outside of this application, or says that the authenticator app has it. */
    OtpRequest requestFor(UUID userId, RecipientRef recipient, String display, BigDecimal amount);

    /**
     * Fails if the limit or the code does not allow it. Call with the wallet locked, before the first change, in a
     * transaction that does not roll back on the exception: a wrong code has to stay counted.
     */
    void authorizeOutgoing(
            UUID userId, UUID walletId, RecipientRef recipient, BigDecimal amount, UUID challengeId, String otp);

    enum Method {
        EMAIL,
        TOTP,
        NONE
    }

    /** @param challengeId, maskedEmail, reference only for {@link Method#EMAIL} */
    record OtpRequest(Method method, UUID challengeId, String maskedEmail, String reference, long expiresIn) {}
}
