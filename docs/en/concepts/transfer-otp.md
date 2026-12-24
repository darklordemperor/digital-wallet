# Transfer OTP and payment approval

**English** · [ภาษาไทย](../../th/concepts/transfer-otp.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## What exactly does the emailed code approve?

A transfer can require confirmation even when the sender is already signed in. With approval enabled, an enrolled customer uses the authenticator path. Other customers get a six-digit code through the simulated mailbox. The email challenge records which payment was proposed.

```mermaid
flowchart TD
    N0["Request approval"] --> N1["Choose method"]
    N1 --> N2["Approval disabled"] --> N3["Continue"]
    N1 --> N4["Enrolled account"] --> N5["Authenticator verification"]
    N1 --> N6["Mock email"] --> N7["Check challenge and payment details"] --> N8["Consume challenge"]
```

## How the wallet implements it

[TransferOtpService.java · L97–108](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferOtpService.java#L97-L108)

```java
if (!otpRequired) {
    return new OtpRequest(Method.NONE, null, null, null, 0);
}
if (mfaVerification.isEnabled(userId)) {
    return new OtpRequest(Method.TOTP, null, null, null, TTL.toSeconds());
}

UUID id = otpRepository.newId();
String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
String reference = reference();
Instant expiresAt = Instant.now(clock).plus(TTL);
otpRepository.insert(id, userId, codeHash(id, code), fingerprint(recipient, amount), reference, expiresAt);
```

The email path stores a challenge ID, a code hash and a fingerprint of the recipient and amount. The class defines a five-minute lifetime and five-attempt limit for email challenges. Those limits describe this path, separate from the time steps used by an authenticator.

[TransferOtpService.java · L142–155](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferOtpService.java#L142-L155)

```java
Instant now = Instant.now(clock);
TransferOtpChallenge challenge = otpRepository
        .findForUpdate(challengeId, userId)
        .filter(c -> c.usable(now, MAX_ATTEMPTS))
        .orElseThrow(TransferOtpException::expired);
boolean sameTransfer = challenge.fingerprint().equals(fingerprint(recipient, amount));
boolean codeMatches = MessageDigest.isEqual(
        challenge.codeHash().getBytes(StandardCharsets.US_ASCII),
        codeHash(challengeId, otp.trim()).getBytes(StandardCharsets.US_ASCII));
if (!sameTransfer || !codeMatches) {
    otpRepository.incrementAttempts(challengeId);
    throw TransferOtpException.invalid();
}
otpRepository.consume(challengeId, now);
```

The service locks the challenge for the current user and checks usability. Changing the recipient or amount makes the comparison fail even with a matching code. A failed comparison counts as an attempt. A successful one consumes the challenge.

## What to check

See [transfer OTP tests](../../../backend/src/test/java/com/example/wallet/TransferOtpIntegrationTest.java). In [the transfer transaction](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L163-L200), replay detection comes before approval. A retry of an already completed payment should return its result without consuming another code.

---

Previous · [Role-based access control](rbac.md) · Next · [Refresh token rotation](refresh-tokens.md)
