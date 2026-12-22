package com.example.wallet.application.usecase;

import com.example.wallet.domain.model.Wallet;
import com.example.wallet.identity.domain.model.User;

public record MyWalletResult(User user, Wallet wallet) {}
