package com.example.wallet.identity.api;

import com.example.wallet.shared.domain.exception.DomainException;

public class InvalidCredentialsException extends DomainException {

    public InvalidCredentialsException() {
        super("INVALID_CREDENTIALS", "Invalid email or password.");
    }
}
