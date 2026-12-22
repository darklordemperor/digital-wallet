package com.example.wallet.shared.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RequestHashUtilTest {

    @Test
    void normalizeMoneyShouldGiveEqualAmountsTheSameScale() {
        assertThat(RequestHashUtil.normalizeMoney(new BigDecimal("1000"))).isEqualTo(new BigDecimal("1000.00"));
        assertThat(RequestHashUtil.normalizeMoney(new BigDecimal("1000.5"))).isEqualTo(new BigDecimal("1000.50"));
        assertThat(RequestHashUtil.normalizeMoney(new BigDecimal("1000.500"))).isEqualTo(new BigDecimal("1000.50"));
    }

    @Test
    void normalizeMoneyShouldRejectSubSatangPrecisionInsteadOfRounding() {
        assertThatThrownBy(() -> RequestHashUtil.normalizeMoney(new BigDecimal("10.005")))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void sha256HexShouldMatchKnownVectorAndBeDeterministic() {
        // SHA-256("abc") from FIPS 180-2.
        assertThat(RequestHashUtil.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(RequestHashUtil.sha256Hex("amount=1000.00"))
                .isEqualTo(RequestHashUtil.sha256Hex("amount=1000.00"))
                .isNotEqualTo(RequestHashUtil.sha256Hex("amount=1000.01"))
                .hasSize(64);
    }
}
