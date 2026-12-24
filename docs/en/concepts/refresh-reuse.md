# Refresh token reuse detection

**English** · [ภาษาไทย](../../th/concepts/refresh-reuse.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Browser sessions

## What happens when two tabs renew at nearly the same time?

Two requests can leave a browser before either receives the replacement cookie. This project allows a short overlap. A revoked credential encountered outside that handling triggers a different decision.

```mermaid
flowchart TD
    N0["Presented credential"] --> N1["Lock record"]
    N1 --> N2["Recent rotation"] --> N3["Follow replacement"] --> N4["Check resulting record"]
    N1 --> N5["Otherwise"] --> N4
    N4 --> N6["Revoked"] --> N7["Revoke active refresh records"]
    N4 --> N8["Active and unexpired"] --> N9["Rotate"]
```

## How the wallet implements it

[RefreshTokenUseCase.java · L45–59](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L45-L59)

```java
// noRollbackFor: on reuse detection the family revocation and audit row must commit even though we answer 401.
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)
public RefreshResult execute(String rawRefreshToken, String requestId) {
    Instant now = Instant.now(clock);
    String tokenHash = tokenService.hashRefreshToken(rawRefreshToken);

    RefreshToken stored = refreshTokenRepository
            .findByTokenHashForUpdate(tokenHash)
            .orElseThrow(InvalidRefreshTokenException::new);

    while (stored.wasRotatedSince(now.minus(ROTATION_GRACE))) {
        stored = refreshTokenRepository
                .findByIdForUpdate(stored.replacedBy())
                .orElseThrow(InvalidRefreshTokenException::new);
    }
```

The token hash selects a row for update. The use case follows replacement links for recent rotations. The [grace constant](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L24) is ten seconds. This branch can advance the chain again, so two successful renewals need not return identical credentials.

[RefreshTokenUseCase.java · L60–76](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L60-L76)

```java
if (stored.isRevoked()) {
    // A rotated (revoked) token is being presented again: assume it was stolen and end every session.
    int revoked = refreshTokenRepository.revokeAllActiveForUser(stored.userId(), now);
    auditTrail.record(new AuditLog(
            stored.userId(),
            "REFRESH_TOKEN_REUSE_DETECTED",
            "REFRESH_TOKEN",
            stored.id(),
            requestId,
            "{\"revokedTokens\":" + revoked + "}"));
    throw new InvalidRefreshTokenException();
}
Instant newExpiresAt = tokenService.refreshTokenExpiry(stored.sessionStartedAt(), now);
// The second check is for a session that began before the limit was introduced or made shorter.
if (stored.isExpired(now) || !newExpiresAt.isAfter(now)) {
    throw new InvalidRefreshTokenException();
}
```

If the resulting record is revoked, the use case revokes active refresh tokens for that user and records the event. Its transaction preserves these changes despite the error response. An expired record is also rejected. This code does not retroactively erase signed access tokens already issued.

## What to check

Compare the timing cases in [RefreshTokenUseCaseTest](../../../backend/src/test/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCaseTest.java). The browser also [coordinates renewals](refresh-coordination.md) to reduce overlapping requests.

---

Previous · [Refresh token rotation](refresh-tokens.md) · Next · [HttpOnly cookies and CSRF](csrf.md)
