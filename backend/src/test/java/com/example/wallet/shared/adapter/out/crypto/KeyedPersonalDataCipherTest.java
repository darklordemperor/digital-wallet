package com.example.wallet.shared.adapter.out.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class KeyedPersonalDataCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String OTHER_KEY =
            Base64.getEncoder().encodeToString("another key of thirty-two bytes!".getBytes());

    private final KeyedPersonalDataCipher cipher = new KeyedPersonalDataCipher(KEY, "");

    @Test
    void encryptingTwiceShouldGiveDifferentTextThatDecryptsToTheSameValue() {
        String first = cipher.encrypt("0811111111");
        String second = cipher.encrypt("0811111111");

        assertThat(first).startsWith("v1:").doesNotContain("0811111111").isNotEqualTo(second);
        assertThat(cipher.decrypt(first)).isEqualTo("0811111111");
        assertThat(cipher.decrypt(second)).isEqualTo("0811111111");
        assertThat(cipher.encrypt(null)).isNull();
        assertThat(cipher.decrypt(null)).isNull();
    }

    @Test
    void indexShouldBeStableForAValueAndDependOnTheKey() {
        assertThat(cipher.index("0811111111"))
                .hasSize(64)
                .isEqualTo(cipher.index("0811111111"))
                .isNotEqualTo(cipher.index("0811111112"))
                .isNotEqualTo(new KeyedPersonalDataCipher(OTHER_KEY, "").index("0811111111"));
    }

    @Test
    void blankKeyShouldFallBackToTheMfaKey() {
        assertThat(new KeyedPersonalDataCipher(" ", KEY).decrypt(cipher.encrypt("x")))
                .isEqualTo("x");
    }

    @Test
    void wrongKeyAndPlainTextShouldFailLoudly() {
        String sealed = cipher.encrypt("0811111111");
        KeyedPersonalDataCipher other = new KeyedPersonalDataCipher(OTHER_KEY, "");

        assertThatThrownBy(() -> other.decrypt(sealed)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher.decrypt("0811111111")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new KeyedPersonalDataCipher("", "")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new KeyedPersonalDataCipher("not base64!", KEY))
                .isInstanceOf(IllegalStateException.class);
    }
}
