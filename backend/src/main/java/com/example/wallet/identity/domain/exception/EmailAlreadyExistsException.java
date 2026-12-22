package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class EmailAlreadyExistsException extends DomainException {

    public EmailAlreadyExistsException(String email) {
        super("EMAIL_ALREADY_EXISTS", "Email '" + email + "' is already registered.");
    }
}
