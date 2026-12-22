package com.example.wallet.identity.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.domain.model.User;
import io.jsonwebtoken.Jwts;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    private static final User USER =
            new User(UUID.randomUUID(), "a@example.com", "x", "A", "USER", Instant.EPOCH, Instant.EPOCH);

    @Test
    void sameKeyShouldAcceptItsTokensAfterARestartAndAnotherKeyShouldNot() throws Exception {
        String key = key("RSA", 2048);
        String pem =
                "-----BEGIN PRIVATE KEY-----\n" + key.replaceAll("(.{64})", "$1\n") + "\n-----END PRIVATE KEY-----";
        String token = service(key).generateAccessToken(USER);

        assertThat(service(pem).parseAccessToken(token))
                .hasValueSatisfying(user -> assertThat(user.userId()).isEqualTo(USER.id()));
        assertThat(service(key("RSA", 2048)).parseAccessToken(token)).isEmpty();
    }

    @Test
    void publicKeySetShouldHaveTheIdOfTheTokensAndNoPrivateParts() throws Exception {
        JwtTokenService service = service(key("RSA", 2048));
        Map<?, ?> jwk = (Map<?, ?>) ((List<?>) service.publicKeySet().get("keys")).getFirst();
        assertThat(jwk.keySet()).map(Object::toString).containsExactlyInAnyOrder("kty", "use", "alg", "kid", "n", "e");
        String header = new String(
                Base64.getUrlDecoder().decode(service.generateAccessToken(USER).split("\\.")[0]));
        String kid = header.replaceAll(".*\"kid\":\"([^\"]+)\".*", "$1");
        assertThat(jwk.get("kid")).isEqualTo(kid);
    }

    @Test
    void tokensWithoutOurSignatureShouldBeRejected() throws Exception {
        String unsigned = Jwts.builder()
                .subject(USER.id().toString())
                .claim("email", USER.email())
                .claim("role", "ADMIN")
                .compact();
        assertThat(service(key("RSA", 2048)).parseAccessToken(unsigned)).isEmpty();
    }

    @Test
    void missingOrUnusableKeyShouldStopTheStartWithoutPrintingIt() throws Exception {
        assertThatThrownBy(() -> properties(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_PRIVATE_KEY");
        assertThatThrownBy(() -> properties(null)).isInstanceOf(IllegalStateException.class);
        for (String bad : new String[] {"not-a-key", key("EC", 256), key("RSA", 1024)}) {
            assertThatThrownBy(() -> service(bad))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("JWT_PRIVATE_KEY")
                    .hasMessageNotContaining(bad)
                    .hasNoCause();
        }
        String key = key("RSA", 2048);
        assertThat(properties(key).toString()).doesNotContain(key);
    }

    @Test
    void lifetimesShouldBePositive() {
        assertThatThrownBy(() -> new JwtProperties("", true, 0, 604800)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties("", true, 900, -1)).isInstanceOf(IllegalStateException.class);
    }

    private static JwtProperties properties(String key) {
        return new JwtProperties(key, false, 900, 604800);
    }

    private static JwtTokenService service(String key) {
        return new JwtTokenService(properties(key), Clock.systemUTC());
    }

    private static String key(String algorithm, int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance(algorithm);
        generator.initialize(bits);
        return Base64.getEncoder()
                .encodeToString(generator.generateKeyPair().getPrivate().getEncoded());
    }
}
