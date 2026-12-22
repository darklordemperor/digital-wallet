package com.example.wallet.domain.exception;

public class InvalidRecipientException extends DomainException {

    public InvalidRecipientException(String message) {
        super("INVALID_RECIPIENT", message);
    }
}
