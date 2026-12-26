package com.example.wallet.interbank.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class BankTransfersUnavailableException extends DomainException {

    public BankTransfersUnavailableException() {
        super("BANK_TRANSFERS_UNAVAILABLE", "Transfers to other banks are not available.");
    }
}
