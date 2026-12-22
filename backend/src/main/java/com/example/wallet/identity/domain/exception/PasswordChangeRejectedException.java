package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** 422 rather than 401: a wrong current password must not look like an expired session to the client. */
public class PasswordChangeRejectedException extends DomainException {

    public PasswordChangeRejectedException(String code, String message) {
        super(code, message);
    }

    public static PasswordChangeRejectedException currentPasswordIncorrect() {
        return new PasswordChangeRejectedException("CURRENT_PASSWORD_INCORRECT", "Current password is incorrect.");
    }

    public static PasswordChangeRejectedException unchanged() {
        return new PasswordChangeRejectedException(
                "PASSWORD_UNCHANGED", "New password must be different from the current password.");
    }
}
