package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** 422: the requested 2FA change does not fit the current state (e.g. enabling twice). */
public class MfaStateException extends DomainException {

    public MfaStateException(String code, String message) {
        super(code, message);
    }
}
