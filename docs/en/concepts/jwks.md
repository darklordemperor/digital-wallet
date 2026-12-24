# JWKS and signing key rotation

**English** · [ภาษาไทย](../../th/concepts/jwks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## How can the notification service recognize a wallet user?

The backend signs tokens with its private key. It publishes the public verification keys together as a JSON Web Key Set, or JWKS. A second service can check the signature without receiving the signing secret.

```mermaid
flowchart TD
    N0["Backend signing key"] --> N1["Signed token"] --> N2["Notification decoder"]
    N3["Current and additional public keys"] --> N4["JWKS endpoint"] --> N2 --> N5["Authenticated subscriber"]
```

## How the wallet implements it

[JwtTokenService.java · L41–45](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L41-L45)

```java
this.signingKey = JwtSigningKey.from(properties);
acceptedKeys.put(signingKey.id(), signingKey.publicJwk());
properties.jwtOtherPublicKeys().stream()
        .map(JwtSigningKey::parsePublicKey)
        .forEach(key -> acceptedKeys.put(key.getId(), key));
```

The accepted set includes the current public key and any configured additional public keys. During a key change the set can include the earlier verification key while tokens signed with it are still valid. The [public endpoint](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/JwksController.java#L20-L23) exposes that set.

[AccessTokens.java · L37–48](../../../notification-service/src/main/java/com/example/notification/config/AccessTokens.java#L37-L48)

```java
JwtDecoder jwtDecoder(@Value("${notification.jwks-uri}") String jwksUri) throws MalformedURLException {
    var keys = JWKSourceBuilder.<SecurityContext>create(
                    URI.create(jwksUri).toURL(), new DefaultResourceRetriever(1000, 2000, 50 * 1024))
            // Tokens with made-up key ids must not make this service call the wallet all the time.
            .rateLimited(5_000)
            .outageTolerantForever()
            .build();
    DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
    processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keys));
    // Spring checks the lifetime and reports it better.
    processor.setJWTClaimsSetVerifier((claims, context) -> {});
    return new NimbusJwtDecoder(processor);
```

The notification service configures a remote key source, limits repeated lookups and selects RS256 verification keys. The processor delegates lifetime checks to Spring. Previously retrieved keys can help during an outage. A new instance still needs a way to obtain its keys.

## What to check

The [public-key contract test](../../../backend/src/test/java/com/example/wallet/AuthAndWalletIntegrationTest.java#L171-L178) checks the response for a public RSA modulus and the absence of the private exponent. Avoid confusing the public endpoint with an endpoint that issues tokens.

---

Previous · [JWT access tokens](jwt.md) · Next · [Role-based access control](rbac.md)
