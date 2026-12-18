package com.example.wallet.domain.exception;

public class TransferAlreadyReversedException extends DomainException {

    public TransferAlreadyReversedException() {
        super("TRANSFER_ALREADY_REVERSED", "This transfer was already reversed.");
    }
}
