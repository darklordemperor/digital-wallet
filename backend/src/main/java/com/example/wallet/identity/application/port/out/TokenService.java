package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.User;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import java.util.Map;
import java.util.Optional;

public interface TokenService {

    String generateAccessToken(User user);

    /** The keys that check access tokens, as a JSON Web Key Set. */
    Map<String, Object> publicKeySet();

    String generateRefreshToken();

    String hashRefreshToken(String rawRefreshToken);

    long accessTokenTtlSeconds();

    long refreshTokenTtlSeconds();

    Optional<AuthenticatedUser> parseAccessToken(String token);
}
