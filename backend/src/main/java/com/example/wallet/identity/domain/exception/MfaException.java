package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** 403: a one-time code is required for this action, or the one given is wrong. */
public class MfaException extends DomainException {

    public MfaException(String code, String message) {
        super(code, message);
    }

    public static MfaException required() {
        return new MfaException("MFA_REQUIRED", "Enter the 6-digit code from your authenticator app.");
    }

    public static MfaException invalid() {
        return new MfaException("MFA_INVALID", "The code is not valid. Try the current code from your app.");
    }
}
