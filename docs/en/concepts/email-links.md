# Password reset and email links

**English** · [ภาษาไทย](../../th/concepts/email-links.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## How can somebody without a password prove who they are?

They can read the emails of the account. So the wallet sends a random link that works once and for a short time. The page never says whether an account exists, because that answer would help an attacker to collect addresses.

```mermaid
flowchart TD
    N0["Email address"] --> N1["always the same answer"] --> N2["link by email"] --> N3["used once"] --> N4["new password, all devices signed out"]
```

## How the wallet implements it

[EmailLinks.java · L38–58](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/EmailLinks.java#L38-L58)

```java
/**
 * The address of the site is a setting. Taken from the request, a caller could make us send links that lead to
 * another site. The token is behind {@code #}, which browsers never send to a server, so it is in no access log.
 *
 * @return empty if the user got such a link a moment ago
 */
public Optional<String> create(UUID userId, EmailLinkPurpose purpose, String path) {
    Instant now = Instant.now(clock);
    if (repository.wasIssuedSince(userId, purpose, now.minus(PAUSE))) {
        return Optional.empty();
    }
    String token = tokenService.generateRefreshToken();
    repository.insert(userId, purpose, tokenService.hashRefreshToken(token), now.plus(purpose.validity()));
    return Optional.of(publicUrl + path + "#token=" + token);
}

public UUID redeem(String token, EmailLinkPurpose purpose) {
    return repository
            .redeem(tokenService.hashRefreshToken(token), purpose, Instant.now(clock))
            .orElseThrow(EmailLinkInvalidException::new);
}
```

The database keeps only the hash of the token. The address of the site is a setting: taken from the request, a caller could make the wallet send links to another site. The token stands behind the # sign, which browsers do not send to servers.

[ResetPasswordUseCase.java · L75–97](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/ResetPasswordUseCase.java#L75-L97)

```java
@Transactional
public void reset(String token, String newPassword, String requestId) {
    UUID userId = emailLinks.redeem(token, EmailLinkPurpose.RESET_PASSWORD);
    User user = userRepository.findById(userId).orElseThrow(EmailLinkInvalidException::new);
    Instant now = Instant.now(clock);

    userRepository.updatePasswordHash(userId, passwordHasher.hash(newPassword));
    // The link came by email, so this also proves the address. And whoever locked the account out, it was not the
    // owner of the new password.
    userRepository.markEmailVerified(userId, now);
    userRepository.resetFailedLogins(userId);
    emailLinks.cancelOpen(userId, EmailLinkPurpose.RESET_PASSWORD);
    int revoked = refreshTokenRepository.revokeAllActiveForUser(userId, now);

    emailSender.sendOutside(
            userId,
            user.email(),
            "Your password was changed",
            "The password of your Digital Wallet was changed, and all devices were signed out.\n\n"
                    + "If it was not you, somebody can read your emails. Change the password of your email account"
                    + " first, then ask for a new password here.");
    audit(userId, "PASSWORD_RESET", requestId, "{\"revokedTokens\":" + revoked + "}");
}
```

One transaction uses up the link, stores the password, ends every session and tells the owner by email. If somebody else did it, that email is how the owner finds out.

## What to check

Run [the integration tests](../../../backend/src/test/java/com/example/wallet/EmailLinksIntegrationTest.java). Then ask for a link for an address without an account and compare the answer. These emails do not appear in the in-app mailbox: a device that is signed in must not be enough to take the account over.

---

Previous · [Idle sessions and signed-in devices](server-sessions.md) · Next · [Passkeys (WebAuthn)](passkeys.md)
