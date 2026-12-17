package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.AuthenticatedUser;
import com.example.wallet.domain.model.User;
import java.util.Optional;

public interface TokenService {

    String generateAccessToken(User user);

    String generateRefreshToken();

    String hashRefreshToken(String rawRefreshToken);

    long accessTokenTtlSeconds();

    long refreshTokenTtlSeconds();

    Optional<AuthenticatedUser> parseAccessToken(String token);
}
