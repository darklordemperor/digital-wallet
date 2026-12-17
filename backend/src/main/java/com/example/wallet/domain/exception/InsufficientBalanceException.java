package com.example.wallet.domain.exception;

public class InsufficientBalanceException extends DomainException {

    public InsufficientBalanceException() {
        super("INSUFFICIENT_BALANCE", "Wallet balance is not enough for this transfer.");
    }
}
