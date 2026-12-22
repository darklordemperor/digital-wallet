package com.example.wallet.recipient.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class InvalidRecipientException extends DomainException {

    public InvalidRecipientException(String message) {
        super("INVALID_RECIPIENT", message);
    }
}
