package com.example.wallet.recipient.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class AliasAlreadyLinkedException extends DomainException {

    public AliasAlreadyLinkedException() {
        super("ALIAS_ALREADY_LINKED", "This phone number or account is already linked to a wallet.");
    }
}
