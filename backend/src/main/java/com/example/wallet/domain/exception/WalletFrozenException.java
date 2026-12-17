package com.example.wallet.domain.exception;

public class WalletFrozenException extends DomainException {

    public WalletFrozenException() {
        super("WALLET_FROZEN", "Wallet is frozen and cannot perform this operation.");
    }
}
