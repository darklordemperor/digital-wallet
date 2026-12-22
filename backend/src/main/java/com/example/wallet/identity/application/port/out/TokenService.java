package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.User;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import java.util.Optional;

public interface TokenService {

    String generateAccessToken(User user);

    String generateRefreshToken();

    String hashRefreshToken(String rawRefreshToken);

    long accessTokenTtlSeconds();

    long refreshTokenTtlSeconds();

    Optional<AuthenticatedUser> parseAccessToken(String token);
}
