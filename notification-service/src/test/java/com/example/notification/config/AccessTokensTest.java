package com.example.notification.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

class AccessTokensTest {

    private static final JWTClaimsSet CLAIMS = new JWTClaimsSet.Builder()
            .subject("5b7e0c1a-0000-7000-8000-000000000001")
            .expirationTime(Date.from(Instant.now().plusSeconds(600)))
            .build();

    @Test
    void knownKeysShouldStayInUseWhileTheWalletIsDown() throws Exception {
        RSAKey key = new RSAKeyGenerator(2048).keyIDFromThumbprint(true).generate();
        HttpServer wallet = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        wallet.createContext("/", exchange -> {
            byte[] body = new JWKSet(key).toString(true).getBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        String uri = "http://localhost:" + wallet.getAddress().getPort() + "/";
        JwtDecoder decoder = new AccessTokens().jwtDecoder(uri);
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), CLAIMS);
        token.sign(new RSASSASigner(key));

        wallet.start();
        assertThat(decoder.decode(token.serialize()).getSubject()).isEqualTo(CLAIMS.getSubject());
        wallet.stop(0);
        assertThat(decoder.decode(token.serialize()).getSubject()).isEqualTo(CLAIMS.getSubject());

        // Started while the wallet is down: "cannot check" and not "bad token".
        assertThatThrownBy(() -> new AccessTokens().jwtDecoder(uri).decode(token.serialize()))
                .isInstanceOf(JwtException.class)
                .isNotInstanceOf(BadJwtException.class);

        // The public key is no secret, so a token "signed" with it, or not signed at all, must fail.
        SignedJWT forged = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(key.getKeyID()).build(), CLAIMS);
        forged.sign(new MACSigner(key.toRSAPublicKey().getEncoded()));
        assertThatThrownBy(() -> decoder.decode(forged.serialize())).isInstanceOf(BadJwtException.class);
        assertThatThrownBy(() -> decoder.decode(new PlainJWT(CLAIMS).serialize()))
                .isInstanceOf(BadJwtException.class);
    }
}
