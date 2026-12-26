# Multi-factor login

**English** · [ภาษาไทย](../../th/concepts/mfa.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## Why does a correct password sometimes open a second screen?

An account with multi-factor authentication enabled needs another proof before the wallet issues a session. A temporary challenge lets the client continue that specific login. It cannot authorize a wallet transfer.

```mermaid
flowchart TD
    N0["Password accepted"] --> N1["Check MFA"]
    N1 --> N2["Disabled"] --> N3["Issue session"]
    N1 --> N4["Enabled"] --> N5["Temporary challenge"] --> N6["Verify second factor"] --> N7["Consume challenge"] --> N3
```

## How the wallet implements it

[LoginUseCase.java · L93–101](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L93-L101)

```java
    if (mfaVerifier.isEnabled(user.id())) {
        // The failed-attempt counter is cleared only after the second factor succeeds.
        String token = randomToken();
        mfaRepository.insertChallenge(user.id(), tokenService.hashRefreshToken(token), now.plus(MFA_CHALLENGE_TTL));
        return new LoginOutcome.MfaRequired(token, MFA_CHALLENGE_TTL.toSeconds());
    }
    userRepository.resetFailedLogins(user.id());
    return new LoginOutcome.Authenticated(sessionStarter.start(user, userAgent));
}
```

The enabled branch returns a temporary random value and stores its hash with an expiry. The other branch can finish immediately. The Angular client can use the response type to decide whether to ask for a code.

[LoginUseCase.java · L119–130](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L119-L130)

```java
if (!mfaVerifier.verify(user.id(), code)) {
    mfaRepository.incrementChallengeAttempts(challenge.id());
    auditTrail.record(new AuditLog(user.id(), "MFA_FAILED", "USER", user.id(), requestId, null));
    boolean lockedNow = userRepository.recordFailedLogin(user.id(), maxFailedAttempts, lockUntil(now));
    if (lockedNow) {
        throw new AccountLockedException(lockUntil(now));
    }
    throw new InvalidMfaChallengeException("The code is not valid. Try the current code from your app.");
}
mfaRepository.consumeChallenge(challenge.id(), now);
userRepository.resetFailedLogins(user.id());
return sessionStarter.start(user, userAgent);
```

A failed verification increments both the challenge attempt count and the failed login count. Success consumes the challenge, resets failed logins and issues the session. The challenge and the authenticator code have different jobs.

## What to check

Compare [the MFA tests](../../../backend/src/test/java/com/example/wallet/MfaIntegrationTest.java) with [transfer approval](transfer-otp.md). Signing in proves who is present. A later transfer can require an additional approval.

---

Previous · [Account lockout](account-lockout.md) · Next · [TOTP and recovery codes](totp.md)
