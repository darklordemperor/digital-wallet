package com.example.wallet.domain.exception;

public class AliasAlreadyLinkedException extends DomainException {

    public AliasAlreadyLinkedException() {
        super("ALIAS_ALREADY_LINKED", "This phone number or account is already linked to a wallet.");
    }
}
