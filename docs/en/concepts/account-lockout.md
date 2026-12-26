# Account lockout

**English** · [ภาษาไทย](../../th/concepts/account-lockout.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## Why can a login fail even after the customer remembers the password?

The wallet tracks unsuccessful attempts against an account. After enough failures, it records a time until which the account is locked. This decision is separate from the number of requests allowed from a particular address.

```mermaid
flowchart TD
    N0["Login"] --> N1["Check lock time"]
    N1 --> N2["Locked"] --> N3["Stop before password check"]
    N1 --> N4["Available"] --> N5["Check password"] --> N6["Failure"] --> N7["Update account counter"]
```

## How the wallet implements it

[LoginUseCase.java · L76–91](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L76-L91)

```java
// noRollbackFor: the failed-attempt counter, the lock and their audit rows must commit although we answer 401/423.
@Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
public LoginOutcome execute(String email, String rawPassword, String userAgent, String requestId) {
    String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
    User user = userRepository.findByEmail(normalizedEmail).orElse(null);
    if (user == null) {
        // As slow as a wrong password. Otherwise the time would tell which emails have an account.
        passwordHasher.matches(rawPassword, unknownUserHash);
        throw new InvalidCredentialsException();
    }
    Instant now = Instant.now(clock);
    requireNotLocked(user, now);

    if (!passwordHasher.matches(rawPassword, user.passwordHash())) {
        handleFailedAttempt(user, now, requestId);
    }
```

The use case checks the lock first. Its transaction explicitly preserves the counter and audit changes when it responds with an invalid-credentials or locked-account error. A rollback here would forget the failed attempt.

[LoginUseCase.java · L141–155](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L141-L155)

```java
private void handleFailedAttempt(User user, Instant now, String requestId) {
    Instant lockUntil = lockUntil(now);
    boolean lockedNow = userRepository.recordFailedLogin(user.id(), maxFailedAttempts, lockUntil);
    auditTrail.record(new AuditLog(user.id(), "LOGIN_FAILED", "USER", user.id(), requestId, null));
    if (lockedNow) {
        auditTrail.record(new AuditLog(
                user.id(),
                "ACCOUNT_LOCKED",
                "USER",
                user.id(),
                requestId,
                "{\"lockedUntil\":\"" + lockUntil + "\"}"));
        throw new AccountLockedException(lockUntil);
    }
    throw new InvalidCredentialsException();
```

The repository reports whether this attempt triggered a lock. The use case records the failed login and, when applicable, the lock event. An ordinary failure and a newly locked account follow separate exception paths.

## What to check

Follow [the second factor](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L119-L130). Incorrect codes also count toward lockout. For a customer with MFA, the successful password step alone does not reset the counter.

---

Previous · [Password hashing with BCrypt](passwords.md) · Next · [Multi-factor login](mfa.md)
