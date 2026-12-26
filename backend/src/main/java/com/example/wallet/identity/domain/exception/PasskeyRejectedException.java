package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** Always the same answer; the reason is in the log. */
public class PasskeyRejectedException extends DomainException {

    public PasskeyRejectedException() {
        super("PASSKEY_REJECTED", "This passkey was not accepted. Please try again.");
    }
}
