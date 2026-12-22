package com.example.wallet.recipient.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class SelfTransferNotAllowedException extends DomainException {

    public SelfTransferNotAllowedException() {
        super("SELF_TRANSFER_NOT_ALLOWED", "Cannot transfer funds to your own wallet.");
    }
}
