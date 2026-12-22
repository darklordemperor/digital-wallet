package com.example.wallet.domain.exception;

public class RecipientLimitException extends DomainException {

    public RecipientLimitException(String code, String message) {
        super(code, message);
    }
}
