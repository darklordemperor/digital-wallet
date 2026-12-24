# TOTP and recovery codes

**English** · [ภาษาไทย](../../th/concepts/totp.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## Why might a code that worked moments ago be rejected?

An authenticator generates time-based one-time passwords, or TOTP. A valid time window is only one condition. The wallet also records whether the matching time step has already been accepted for that user.

```mermaid
flowchart TD
    N0["Submitted code"] --> N1["Choose verifier"]
    N1 --> N2["Six digits"] --> N3["Find matching time step"] --> N4["Atomically mark step used"]
    N1 --> N5["Recovery code"] --> N6["Normalize and consume stored match"]
```

## How the wallet implements it

[MfaVerifier.java · L47–53](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/MfaVerifier.java#L47-L53)

```java
    if (trimmed.matches("\\d{6}")) {
        return verifyTotp(totp, trimmed);
    }
    String normalized = normalizeRecoveryCode(trimmed);
    return !normalized.isEmpty()
            && mfaRepository.useRecoveryCode(userId, RequestHashUtil.sha256Hex(normalized), Instant.now(clock));
}
```

The verifier routes a six-digit input to TOTP. Other inputs take the recovery-code path. It normalizes the recovery code before looking up its hash and recording its use.

[MfaVerifier.java · L64–70](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/MfaVerifier.java#L64-L70)

```java
private boolean verifyTotp(UserTotp totp, String code) {
    byte[] secret = secretCipher.decrypt(totp.secretCiphertext());
    long currentStep = Totp.stepAt(Instant.now(clock).getEpochSecond());
    OptionalLong step = Totp.matchingStep(secret, code, currentStep, DRIFT_STEPS);
    // markStepUsed is atomic: a code seen twice (replay, double submit) is accepted only once.
    return step.isPresent() && mfaRepository.markStepUsed(totp.userId(), step.getAsLong());
}
```

The server decrypts the enrolled secret and gets the current step from its clock. The matching function allows the configured drift. Even when the code matches, the repository must successfully mark the step used. Two submissions of the same step cannot both claim it.

## What to check

Read [the MFA scenarios](../../../backend/src/test/java/com/example/wallet/MfaIntegrationTest.java). When testing login and immediate transfer approval with the same account, distinguish a previously consumed step from an expired transfer challenge.

---

Previous · [Multi-factor login](mfa.md) · Next · [JWT access tokens](jwt.md)
