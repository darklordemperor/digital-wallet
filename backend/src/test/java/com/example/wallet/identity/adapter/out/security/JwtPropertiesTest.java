package com.example.wallet.identity.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.domain.model.User;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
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
        String token = service(key).generateAccessToken(USER, UUID.randomUUID());

        assertThat(service(pem).parseAccessToken(token))
                .hasValueSatisfying(user -> assertThat(user.userId()).isEqualTo(USER.id()));
        assertThat(service(key("RSA", 2048)).parseAccessToken(token)).isEmpty();
    }

    /** The three steps of a replacement; at each one, both kinds of instance are running. */
    @Test
    void tokensOfBothKeysShouldBeAcceptedWhileTheKeyIsReplaced() throws Exception {
        KeyPair oldKey = pair();
        KeyPair newKey = pair();
        JwtTokenService before = service(oldKey);
        JwtTokenService prepared = service(oldKey, newKey);
        JwtTokenService switched = service(newKey, oldKey);
        JwtTokenService finished = service(newKey);

        String oldToken = before.generateAccessToken(USER, UUID.randomUUID());
        String newToken = switched.generateAccessToken(USER, UUID.randomUUID());

        assertThat(prepared.parseAccessToken(oldToken)).isPresent();
        assertThat(prepared.parseAccessToken(newToken)).isPresent();
        assertThat(switched.parseAccessToken(oldToken)).isPresent();
        assertThat(finished.parseAccessToken(newToken)).isPresent();
        assertThat(finished.parseAccessToken(oldToken)).isEmpty();
        // Without the first step, instances that have not been restarted would reject the new tokens.
        assertThat(before.parseAccessToken(newToken)).isEmpty();
        assertThat((List<?>) switched.publicKeySet().get("keys")).hasSize(2);
    }

    @Test
    void aPrivateKeyInTheListOfPublicKeysShouldStopTheStartWithoutPrintingIt() throws Exception {
        String privateKey = key("RSA", 2048);
        JwtProperties wrong = new JwtProperties(privateKey, List.of(privateKey), false, 900, 604800, 43200);
        assertThatThrownBy(() -> new JwtTokenService(wrong, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_OTHER_PUBLIC_KEYS")
                .hasMessageNotContaining(privateKey)
                .hasNoCause();
    }

    private static JwtTokenService service(KeyPair own, KeyPair... others) {
        List<String> otherKeys = Arrays.stream(others)
                .map(other ->
                        Base64.getEncoder().encodeToString(other.getPublic().getEncoded()))
                .toList();
        String ownKey = Base64.getEncoder().encodeToString(own.getPrivate().getEncoded());
        return new JwtTokenService(new JwtProperties(ownKey, otherKeys, false, 900, 604800, 43200), Clock.systemUTC());
    }

    private static KeyPair pair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    @Test
    void publicKeySetShouldHaveTheIdOfTheTokensAndNoPrivateParts() throws Exception {
        JwtTokenService service = service(key("RSA", 2048));
        Map<?, ?> jwk = (Map<?, ?>) ((List<?>) service.publicKeySet().get("keys")).getFirst();
        assertThat(jwk.keySet()).map(Object::toString).containsExactlyInAnyOrder("kty", "use", "alg", "kid", "n", "e");
        String header = new String(Base64.getUrlDecoder()
                .decode(service.generateAccessToken(USER, UUID.randomUUID()).split("\\.")[0]));
        assertThat(header).contains("\"kid\":\"" + jwk.get("kid") + "\"");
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
        assertThatThrownBy(() -> new JwtProperties("", List.of(), true, 0, 604800, 43200))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties("", List.of(), true, 900, -1, 43200))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties("", List.of(), true, 900, 604800, 0))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void renewingShouldNotExtendASessionBeyondItsLongestTime() throws Exception {
        JwtTokenService service = new JwtTokenService(
                new JwtProperties(key("RSA", 2048), List.of(), false, 900, 3600, 43200), Clock.systemUTC());
        Instant start = Instant.parse("2026-12-18T00:00:00Z");

        assertThat(service.refreshTokenExpiry(start, start)).isEqualTo(start.plusSeconds(3600));
        Instant late = start.plusSeconds(43200 - 60);
        assertThat(service.refreshTokenExpiry(start, late)).isEqualTo(start.plusSeconds(43200));
        // The cookie must not live longer than the session either.
        assertThat(properties(key("RSA", 2048)).refreshTokenTtlSeconds()).isEqualTo(43200);
    }

    private static JwtProperties properties(String key) {
        return new JwtProperties(key, List.of(), false, 900, 604800, 43200);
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
