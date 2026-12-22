package com.example.wallet.transfer.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class TransferAlreadyReversedException extends DomainException {

    public TransferAlreadyReversedException() {
        super("TRANSFER_ALREADY_REVERSED", "This transfer was already reversed.");
    }
}
