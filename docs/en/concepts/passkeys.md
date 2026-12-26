# Passkeys (WebAuthn)

**English** · [ภาษาไทย](../../th/concepts/passkeys.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## Why can a fake website not steal a passkey?

The device signs a random challenge of the server with a private key that never leaves it. The browser adds the address of the page to what is signed. A copy of the site has another address, so its signature is worthless here. The server stores only the public key.

```mermaid
flowchart TD
    N0["Server: challenge"] --> N1["device unlocked"] --> N2["signs challenge and address"] --> N3["Server: public key"]
    N3 --> N4["matches"] --> N5["session"]
    N3 --> N6["does not"] --> N7["refused"]
```

## How the wallet implements it

[WebAuthnPasskeyVerifier.java · L90–117](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/WebAuthnPasskeyVerifier.java#L90-L117)

```java
@Override
public Use verifyUse(String credentialJson, Predicate<byte[]> challenge, Function<byte[], Optional<Passkey>> find) {
    try {
        AuthenticationData data = parse(webAuthn::parseAuthenticationResponseJSON, credentialJson);
        ServerProperty server = server(data.getCollectedClientData(), challenge);
        Passkey passkey = find.apply(data.getCredentialId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown passkey"));
        requireOwner(data.getUserHandle(), passkey.userId());
        var stored = new CredentialRecordImpl(
                null,
                null,
                null,
                null,
                passkey.signCount(),
                keys.convert(passkey.publicKey()),
                null,
                null,
                null,
                null);
        webAuthn.verify(data, new AuthenticationParameters(server, stored, null, USER_VERIFICATION_REQUIRED));
        return new Use(
                passkey,
                data.getAuthenticatorData().getSignCount(),
                data.getAuthenticatorData().isFlagBS());
    } catch (VerificationException | IllegalArgumentException ex) {
        throw rejected(ex);
    }
}
```

The library checks signature, address, domain, counter and whether the user unlocked the device. That unlocking is the second factor, so no code is needed afterwards.

[WebAuthnPasskeyVerifier.java · L129–135](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/WebAuthnPasskeyVerifier.java#L129-L135)

```java
private ServerProperty server(CollectedClientData page, Predicate<byte[]> challenge) {
    Challenge signed = page == null ? null : page.getChallenge();
    if (signed == null || !challenge.test(signed.getValue())) {
        throw new IllegalArgumentException("Unknown, expired or used challenge");
    }
    return new ServerProperty(origins, domain, new DefaultChallenge(signed.getValue()));
}
```

The challenge comes from the signed answer and is looked up and used up. A recorded answer therefore fails the second time.

## What to check

Read the attacks in [the tests](../../../backend/src/test/java/com/example/wallet/PasskeyIntegrationTest.java): another site, a repeated answer, a copied key and somebody else’s key. Passkeys belong to the domain, so a new domain means new passkeys for everybody.

---

Previous · [Password reset and email links](email-links.md) · Next · [Old audit months in object storage](cold-storage.md)
