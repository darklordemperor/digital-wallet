package com.example.wallet.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TotpTest {

    /** RFC 6238 appendix B test key for SHA1. */
    private static final byte[] RFC_KEY = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void shouldMatchRfc6238Vectors() {
        // RFC vectors are 8 digits; the 6-digit code is their last six digits.
        assertThat(Totp.code(RFC_KEY, Totp.stepAt(59))).isEqualTo("287082");
        assertThat(Totp.code(RFC_KEY, Totp.stepAt(1111111109))).isEqualTo("081804");
        assertThat(Totp.code(RFC_KEY, Totp.stepAt(1234567890))).isEqualTo("005924");
        assertThat(Totp.code(RFC_KEY, Totp.stepAt(2000000000))).isEqualTo("279037");
    }

    @Test
    void shouldAcceptOneStepOfDriftOnly() {
        long step = Totp.stepAt(1_800_000_000L);
        String previous = Totp.code(RFC_KEY, step - 1);
        String old = Totp.code(RFC_KEY, step - 2);

        assertThat(Totp.matchingStep(RFC_KEY, previous, step, 1)).hasValue(step - 1);
        assertThat(Totp.matchingStep(RFC_KEY, old, step, 1)).isEmpty();
        assertThat(Totp.matchingStep(RFC_KEY, "12345", step, 1)).isEmpty();
        assertThat(Totp.matchingStep(RFC_KEY, "abcdef", step, 1)).isEmpty();
    }

    @Test
    void driftWindowShouldReturnTheExactMatchingStepOnBothSides() {
        long step = Totp.stepAt(1_800_000_000L);

        assertThat(Totp.matchingStep(RFC_KEY, Totp.code(RFC_KEY, step + 1), step, 1))
                .hasValue(step + 1);
        assertThat(Totp.matchingStep(RFC_KEY, Totp.code(RFC_KEY, step), step, 1))
                .hasValue(step);
        // Window 0 accepts the current step only.
        assertThat(Totp.matchingStep(RFC_KEY, Totp.code(RFC_KEY, step + 1), step, 0))
                .isEmpty();
        assertThat(Totp.matchingStep(RFC_KEY, Totp.code(RFC_KEY, step), step, 0))
                .hasValue(step);
        assertThat(Totp.matchingStep(RFC_KEY, null, step, 1)).isEmpty();
        assertThat(Totp.matchingStep(RFC_KEY, "1234567", step, 1)).isEmpty();
    }

    @Test
    void base32ShouldMatchRfc4648VectorsForEveryPaddingLength() {
        // RFC 4648 section 10, without "=" padding (authenticator apps do not need it).
        String[][] vectors = {
            {"f", "MY"},
            {"fo", "MZXQ"},
            {"foo", "MZXW6"},
            {"foob", "MZXW6YQ"},
            {"fooba", "MZXW6YTB"},
            {"foobar", "MZXW6YTBOI"}
        };
        for (String[] vector : vectors) {
            byte[] raw = vector[0].getBytes(StandardCharsets.US_ASCII);
            assertThat(Totp.base32Encode(raw)).as(vector[0]).isEqualTo(vector[1]);
            assertThat(Totp.base32Decode(vector[1])).as(vector[1]).isEqualTo(raw);
            assertThat(Totp.base32Decode(vector[1].toLowerCase(java.util.Locale.ROOT) + "======"))
                    .isEqualTo(raw);
        }
        assertThat(Totp.base32Encode(new byte[0])).isEmpty();
    }

    @Test
    void base32DecodeShouldRejectNonAlphabetCharacters() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> Totp.base32Decode("MZXW1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void base32ShouldRoundTripAndMatchKnownEncoding() {
        assertThat(Totp.base32Encode(RFC_KEY)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Totp.base32Decode("gezd gnbv gy3t qojq gezd gnbv gy3t qojq")).isEqualTo(RFC_KEY);
    }

    @Test
    void otpauthUriShouldEncodeLabel() {
        assertThat(Totp.otpauthUri("Digital Wallet", "a+b@example.com", "ABC"))
                .isEqualTo("otpauth://totp/Digital%20Wallet:a%2Bb%40example.com?secret=ABC&issuer=Digital%20Wallet"
                        + "&algorithm=SHA1&digits=6&period=30");
    }
}
