package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** Unknown, expired and used links look the same from outside. */
public class EmailLinkInvalidException extends DomainException {

    public EmailLinkInvalidException() {
        super("EMAIL_LINK_INVALID", "This link has expired or was used already. Please ask for a new one.");
    }
}
