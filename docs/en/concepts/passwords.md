# Password hashing with BCrypt

**English** · [ภาษาไทย](../../th/concepts/passwords.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## How can the wallet check a password without retrieving the original?

A customer chooses a password during registration. Later, the login service needs a yes or no decision. The wallet stores an encoded verifier and asks a password encoder to compare it with the submitted value.

```mermaid
flowchart TD
    N0["Registration password"] --> N1["BCrypt encoder"] --> N2["Stored password hash"]
    N3["Login password"] --> N4["Encoder matches"]
    N2 --> N4 --> N5["Login decision"]
```

## How the wallet implements it

[SecurityConfig.java · L130–133](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L130-L133)

```java
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

Spring supplies the BCrypt implementation. The identity module depends on a password hashing interface, so its login rules do not need to know the format of the stored verifier.

[BcryptPasswordHasher.java · L16–24](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/BcryptPasswordHasher.java#L16-L24)

```java
@Override
public String hash(String rawPassword) {
    return passwordEncoder.encode(rawPassword);
}

@Override
public boolean matches(String rawPassword, String encodedPassword) {
    return passwordEncoder.matches(rawPassword, encodedPassword);
}
```

Registration uses the encode operation. Login passes both the submitted password and stored value to matches. The encoder reads the salt and work settings from the stored result. Comparing two independently generated strings would give the wrong test.

## What to check

Open [the password step](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L83-L100). Follow a mismatch into the failed-attempt handler and a match into the optional second factor. A match alone does not always create a session.

---

Previous · [Alert rules and Alertmanager](alertmanager.md) · Next · [Account lockout](account-lockout.md)
