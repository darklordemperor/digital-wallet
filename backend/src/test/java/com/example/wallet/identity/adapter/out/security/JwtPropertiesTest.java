package com.example.wallet.identity.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    private static final String VALID_SECRET = "a-valid-secret-that-is-at-least-32-bytes";

    @Test
    void shouldAcceptSecretOfAtLeast32Bytes() {
        assertThatCode(() -> new JwtProperties(VALID_SECRET, 900, 604800)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectMissingSecret() {
        assertThatThrownBy(() -> new JwtProperties("", 900, 604800))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> new JwtProperties(null, 900, 604800)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectShortSecret() {
        assertThatThrownBy(() -> new JwtProperties("too-short", 900, 604800))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void shouldRejectNonPositiveTtl() {
        assertThatThrownBy(() -> new JwtProperties(VALID_SECRET, 0, 604800)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties(VALID_SECRET, 900, -1)).isInstanceOf(IllegalStateException.class);
    }
}
