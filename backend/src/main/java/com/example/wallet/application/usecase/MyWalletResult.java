package com.example.wallet.application.usecase;

import com.example.wallet.domain.model.User;
import com.example.wallet.domain.model.Wallet;

public record MyWalletResult(User user, Wallet wallet) {}
