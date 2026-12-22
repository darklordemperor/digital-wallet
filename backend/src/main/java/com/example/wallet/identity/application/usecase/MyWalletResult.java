package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.domain.model.Wallet;

public record MyWalletResult(User user, Wallet wallet) {}
