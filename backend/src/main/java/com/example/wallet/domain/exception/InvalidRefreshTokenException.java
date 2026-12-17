package com.example.wallet.domain.exception;

public class InvalidRefreshTokenException extends DomainException {

    public InvalidRefreshTokenException() {
        super("INVALID_REFRESH_TOKEN", "Refresh token is invalid, expired, or revoked.");
    }
}
