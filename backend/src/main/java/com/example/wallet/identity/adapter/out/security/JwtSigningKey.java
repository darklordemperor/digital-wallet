package com.example.wallet.identity.adapter.out.security;

import io.jsonwebtoken.security.Jwks;
import io.jsonwebtoken.security.RsaPublicJwk;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * The key pair of the access tokens. Only this application has the private half. Everyone else gets the public half,
 * which checks tokens but cannot sign them. The key id is a hash of the public key, so a new key gets a new id.
 */
record JwtSigningKey(PrivateKey privateKey, RSAPublicKey publicKey, RsaPublicJwk publicJwk) {

    private static final int MIN_KEY_BITS = 2048;

    static JwtSigningKey from(JwtProperties properties) {
        String configured = properties.jwtPrivateKey();
        try {
            return configured == null || configured.isBlank() ? generate() : parse(configured);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            // Without the cause: its message could quote the key.
            throw new IllegalStateException(
                    "wallet.security.jwt-private-key (JWT_PRIVATE_KEY) must be an RSA private key in PKCS#8 form");
        }
    }

    private static JwtSigningKey generate() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(MIN_KEY_BITS);
        KeyPair pair = generator.generateKeyPair();
        return of(pair.getPrivate(), (RSAPublicKey) pair.getPublic());
    }

    private static JwtSigningKey parse(String text) throws GeneralSecurityException {
        String base64 = text.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        KeyFactory rsa = KeyFactory.getInstance("RSA");
        PrivateKey privateKey =
                rsa.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
        if (!(privateKey instanceof RSAPrivateCrtKey crt)) {
            throw new IllegalArgumentException("no public exponent");
        }
        if (crt.getModulus().bitLength() < MIN_KEY_BITS) {
            throw new IllegalStateException("JWT_PRIVATE_KEY must have at least " + MIN_KEY_BITS + " bits");
        }
        return of(crt, (RSAPublicKey)
                rsa.generatePublic(new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent())));
    }

    private static JwtSigningKey of(PrivateKey privateKey, RSAPublicKey publicKey) {
        return new JwtSigningKey(privateKey, publicKey, toJwk(publicKey));
    }

    private static RsaPublicJwk toJwk(RSAPublicKey publicKey) {
        return Jwks.builder()
                .key(publicKey)
                .idFromThumbprint()
                .publicKeyUse("sig")
                .algorithm("RS256")
                .build();
    }

    /** Only the public half of another key: enough to accept its tokens. */
    static RsaPublicJwk parsePublicKey(String base64) {
        try {
            PublicKey key = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(base64.trim())));
            if (key instanceof RSAPublicKey rsa && rsa.getModulus().bitLength() >= MIN_KEY_BITS) {
                return toJwk(rsa);
            }
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            // Same message below. It does not quote the value: somebody could have put a private key here.
        }
        throw new IllegalStateException(
                "wallet.security.jwt-other-public-keys (JWT_OTHER_PUBLIC_KEYS) must be RSA public"
                        + " keys in X.509 form with at least " + MIN_KEY_BITS + " bits");
    }

    String id() {
        return publicJwk.getId();
    }

    /** Never print the key. */
    @Override
    public String toString() {
        return "JwtSigningKey[" + id() + "]";
    }
}
