package com.example.wallet.recipient.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class RecipientLimitException extends DomainException {

    public RecipientLimitException(String code, String message) {
        super(code, message);
    }
}
