package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class InvalidRefreshTokenException extends DomainException {

    public InvalidRefreshTokenException() {
        super("INVALID_REFRESH_TOKEN", "Refresh token is invalid, expired, or revoked.");
    }
}
