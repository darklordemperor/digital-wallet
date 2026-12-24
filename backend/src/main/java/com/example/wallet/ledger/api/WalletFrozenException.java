package com.example.wallet.ledger.api;

import com.example.wallet.shared.domain.exception.DomainException;

public class WalletFrozenException extends DomainException {

    public WalletFrozenException() {
        super("WALLET_FROZEN", "Wallet is frozen and cannot perform this operation.");
    }
}
