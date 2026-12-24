package com.example.wallet.identity.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class AesGcmSecretCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void shouldRoundTripWithFreshNonceEachTime() {
        AesGcmSecretCipher cipher = new AesGcmSecretCipher(KEY, "");
        byte[] secret = "totp-secret-bytes".getBytes();

        String first = cipher.encrypt(secret);
        String second = cipher.encrypt(secret);

        assertThat(first).startsWith("v2:").isNotEqualTo(second);
        assertThat(cipher.decrypt(first)).isEqualTo(secret);
    }

    @Test
    void shouldRejectTamperedCiphertextAndWrongKeys() {
        AesGcmSecretCipher cipher = new AesGcmSecretCipher(KEY, "");
        String sealed = cipher.encrypt(new byte[] {1, 2, 3});
        byte[] raw = Base64.getDecoder().decode(sealed.substring(sealed.lastIndexOf(':') + 1));
        raw[raw.length - 1] ^= 1;

        assertThatThrownBy(() -> cipher.decrypt(
                        cipher.currentPrefix() + Base64.getEncoder().encodeToString(raw)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new AesGcmSecretCipher("", "")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new AesGcmSecretCipher(Base64.getEncoder().encodeToString(new byte[16]), ""))
                .isInstanceOf(IllegalStateException.class);
    }
}
