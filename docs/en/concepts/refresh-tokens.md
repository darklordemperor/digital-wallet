# Refresh token rotation

**English** · [ภาษาไทย](../../th/concepts/refresh-tokens.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Browser sessions

## How does a customer stay signed in after the access token expires?

The browser can request a fresh access token using a separate random credential held in a cookie. The backend keeps a record of that credential so it can expire, replace or revoke it. Each successful renewal produces a new pair.

```mermaid
flowchart TD
    N0["Refresh cookie"] --> N1["Hash and lock stored record"] --> N2["Check validity"] --> N3["Create next pair"] --> N4["Store replacement hash"] --> N5["Retire previous record"]
```

## How the wallet implements it

[JwtTokenService.java · L79–94](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L79-L94)

```java
public String generateRefreshToken() {
    byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
    secureRandom.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
}

@Override
public String hashRefreshToken(String rawRefreshToken) {
    try {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashed = digest.digest(rawRefreshToken.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hashed);
    } catch (NoSuchAlgorithmException ex) {
        throw new IllegalStateException("SHA-256 algorithm not available", ex);
    }
}
```

The refresh credential is random data encoded for transport. The backend computes a SHA-256 hash for lookup. Unlike the signed access token, this credential does not carry the user’s role or account information.

[RefreshTokenUseCase.java · L98–113](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L98-L113)

```java
User user = userRepository.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);

String newAccessToken = tokenService.generateAccessToken(user, stored.sessionId());
String newRawRefreshToken = tokenService.generateRefreshToken();
String newRefreshTokenHash = tokenService.hashRefreshToken(newRawRefreshToken);
RefreshToken replacement = refreshTokenRepository.insert(new NewRefreshToken(
        user.id(),
        newRefreshTokenHash,
        newExpiresAt,
        stored.sessionId(),
        stored.sessionStartedAt(),
        lastActiveAt,
        stored.userAgent()));
refreshTokenRepository.rotate(stored.id(), replacement.id(), now);

return new RefreshResult(newAccessToken, newRawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds());
```

The use case reloads the user, issues a new access token and inserts the replacement refresh hash. The replacement keeps the session, its start and the time of the last activity. The old record is linked to it in the same transaction. The browser receives the replacement through [the cookie writer](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/RefreshTokenCookie.java#L36-L39).

## What to check

Follow [the rotation integration test](../../../backend/src/test/java/com/example/wallet/AuthAndWalletIntegrationTest.java#L101). An expired access token and a revoked refresh credential need different responses. Read [reuse detection](refresh-reuse.md) for concurrent browser tabs.

---

Previous · [Transfer OTP and payment approval](transfer-otp.md) · Next · [Refresh token reuse detection](refresh-reuse.md)
