# Rollback rules and failed logins

**English** · [ภาษาไทย](../../th/concepts/transaction-rollback.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Method calls and transactions

## Why should an unsuccessful login leave a database change?

A rejected password can still be important account history. If the failed-attempt counter rolled back every time a customer received an error, repeated wrong passwords could never reach the lock threshold.

```mermaid
flowchart TD
    N0["Known user with wrong password"] --> N1["Record attempt and audit"] --> N2["Throw login exception"] --> N3["Rollback rule allows commit"] --> N4["Return login error"]
    N5["Unknown user"] --> N6["Reject before counter update"]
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

Spring normally rolls back on an unchecked exception. This method names two exceptions that should not trigger that default. For a known account, a password mismatch reaches the failure handler. An unknown email exits before that update, after a comparison that takes as long as a real one.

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

The handler records a failed attempt and writes an audit entry. Reaching the threshold adds a lock event and raises `AccountLockedException`. Otherwise it raises `InvalidCredentialsException`. The rule allows these writes to commit if the transaction is otherwise healthy.

## What to check

Read [the lockout test](../../../backend/src/test/java/com/example/wallet/AccountSecurityIntegrationTest.java#L41-L75). It checks the next request with the right password after five wrong attempts. This observable behavior depends on state surviving earlier rejected requests.

---

Previous · [Transaction propagation](transaction-propagation.md) · Next · [Transaction completion callbacks](transaction-callbacks.md)
