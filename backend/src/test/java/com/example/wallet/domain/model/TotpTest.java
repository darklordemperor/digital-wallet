package com.example.wallet.domain.model;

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
