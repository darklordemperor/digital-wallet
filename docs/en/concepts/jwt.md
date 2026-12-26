# JWT access tokens

**English** · [ภาษาไทย](../../th/concepts/jwt.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## How does a request identify the customer after login?

The backend issues a signed JSON Web Token, or JWT. Angular attaches it to a request as a bearer credential. The backend checks the signature and reads the signed identity before the controller can act for a customer.

```mermaid
flowchart TD
    N0["Login"] --> N1["Sign claims"] --> N2["Access token"] --> N3["Bearer request"] --> N4["Verify signed claims"] --> N5["Authenticated user"]
```

## How the wallet implements it

[JwtTokenService.java · L51–66](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L51-L66)

```java
public String generateAccessToken(User user, UUID sessionId) {
    Instant now = Instant.now(clock);
    Instant expiresAt = now.plusSeconds(properties.accessTokenTtlSeconds());
    return Jwts.builder()
            .header()
            .keyId(signingKey.id())
            .and()
            .subject(user.id().toString())
            .claim("email", user.email())
            .claim("role", user.role())
            .claim("sid", sessionId.toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey.privateKey(), Jwts.SIG.RS256)
            .compact();
}
```

The subject is the user ID. Email, role and session ID (`sid`) are additional claims. The header identifies the signing key, and the expiration is calculated from the configured lifetime. Signing provides a way to verify the claims. The payload remains readable, so the token itself must stay private.

[JwtTokenService.java · L114–137](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L114-L137)

```java
public Optional<AuthenticatedUser> parseAccessToken(String token) {
    try {
        Claims claims = Jwts.parser()
                // An unknown key id gives null, which rejects the token.
                .keyLocator(header -> publicKey(header.get("kid")))
                .clock(() -> Date.from(Instant.now(clock)))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        String email = claims.get("email", String.class);
        String role = claims.get("role", String.class);
        if (email == null || role == null) {
            return Optional.empty();
        }
        // Tokens of the previous version have no session.
        String sessionId = claims.get("sid", String.class);
        return Optional.of(
                new AuthenticatedUser(userId, email, role, sessionId == null ? null : UUID.fromString(sessionId)));
    } catch (JwtException | IllegalArgumentException ex) {
        return Optional.empty();
    }
}
```

The parser looks up the verification key using the key ID and checks the signed claims against the application clock. Malformed tokens and missing required identity fields produce an empty result. The [authentication filter](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/security/JwtAuthenticationFilter.java#L49-L65) installs the principal only on success, and only if [the session of the token](server-sessions.md) is still active.

## What to check

Follow the principal into [TransferController](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L62-L69). The sender comes from authentication. The form supplies payment details. For session renewal, follow [refresh rotation](refresh-tokens.md).

---

Previous · [TOTP and recovery codes](totp.md) · Next · [JWKS and signing key rotation](jwks.md)
