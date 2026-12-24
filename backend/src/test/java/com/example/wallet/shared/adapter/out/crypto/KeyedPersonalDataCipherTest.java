package com.example.wallet.shared.adapter.out.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class KeyedPersonalDataCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String OTHER_KEY =
            Base64.getEncoder().encodeToString("another key of thirty-two bytes!".getBytes());

    private final KeyedPersonalDataCipher cipher = cipher(KEY, "");

    @Test
    void encryptingTwiceShouldGiveDifferentTextThatDecryptsToTheSameValue() {
        String first = cipher.encrypt("0811111111");
        String second = cipher.encrypt("0811111111");

        assertThat(first).startsWith("v2:").doesNotContain("0811111111").isNotEqualTo(second);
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
                .isNotEqualTo(cipher(OTHER_KEY, "").index("0811111111"));
    }

    @Test
    void blankKeyShouldFallBackToTheMfaKey() {
        assertThat(cipher(" ", KEY).decrypt(cipher.encrypt("x"))).isEqualTo("x");
    }

    @Test
    void wrongKeyAndPlainTextShouldFailLoudly() {
        String sealed = cipher.encrypt("0811111111");
        KeyedPersonalDataCipher other = cipher(OTHER_KEY, "");

        assertThatThrownBy(() -> other.decrypt(sealed)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher.decrypt("0811111111")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher("", "")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher("not base64!", KEY)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void replacingTheKeyShouldKeepValuesReadableAndTheIndexUnchanged() {
        String old = cipher.encrypt("0811111111");
        String legacy = "v1:" + old.substring(old.lastIndexOf(':') + 1);
        KeyedPersonalDataCipher replaced = new KeyedPersonalDataCipher(OTHER_KEY, "", KEY, "", KEY);

        assertThat(replaced.decrypt(old)).isEqualTo("0811111111");
        assertThat(replaced.decrypt(legacy)).isEqualTo("0811111111");
        assertThat(replaced.index("0811111111")).isEqualTo(cipher.index("0811111111"));
        assertThat(replaced.hasOtherKeys()).isTrue();
        assertThat(cipher.hasOtherKeys()).isFalse();

        String moved = replaced.reencrypt(legacy);
        assertThat(moved).startsWith(replaced.currentPrefix());
        assertThat(old).doesNotStartWith(replaced.currentPrefix());
        // The old key is no longer needed for it.
        assertThat(new KeyedPersonalDataCipher(OTHER_KEY, "", "", "", KEY).decrypt(moved))
                .isEqualTo("0811111111");
    }

    @Test
    void replacingTheMfaKeyShouldCoverNumbersThatUseAKeyDerivedFromIt() {
        String old = cipher("", KEY).encrypt("0811111111");
        assertThat(new KeyedPersonalDataCipher("", OTHER_KEY, "", KEY, KEY).decrypt(old))
                .isEqualTo("0811111111");
    }

    @Test
    void replacingTheKeyWithoutFixingTheIndexShouldStopTheStart() {
        assertThatThrownBy(() -> new KeyedPersonalDataCipher(OTHER_KEY, "", KEY, "", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PII_INDEX_KEY");
        assertThatThrownBy(() -> new KeyedPersonalDataCipher("", OTHER_KEY, "", KEY, ""))
                .hasMessageContaining("PII_INDEX_KEY");
    }

    private static KeyedPersonalDataCipher cipher(String key, String mfaKey) {
        return new KeyedPersonalDataCipher(key, mfaKey, "", "", "");
    }
}
