package com.example.wallet.domain.exception;

public class SelfTransferNotAllowedException extends DomainException {

    public SelfTransferNotAllowedException() {
        super("SELF_TRANSFER_NOT_ALLOWED", "Cannot transfer funds to your own wallet.");
    }
}
