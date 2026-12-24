package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** 401 on the second login step: unknown, expired, used or exhausted challenge, or a wrong code. */
public class InvalidMfaChallengeException extends DomainException {

    public InvalidMfaChallengeException() {
        super("INVALID_MFA_CHALLENGE", "The sign-in code is invalid or expired. Sign in again.");
    }

    public InvalidMfaChallengeException(String message) {
        super("INVALID_MFA_CODE", message);
    }
}
