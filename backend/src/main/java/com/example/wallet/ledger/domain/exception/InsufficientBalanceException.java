package com.example.wallet.ledger.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

public class InsufficientBalanceException extends DomainException {

    public InsufficientBalanceException() {
        super("INSUFFICIENT_BALANCE", "Wallet balance is not enough for this transfer.");
    }
}
