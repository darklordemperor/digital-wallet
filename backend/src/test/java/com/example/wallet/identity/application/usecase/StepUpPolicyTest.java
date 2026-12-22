package com.example.wallet.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.example.wallet.identity.domain.exception.MfaException;
import com.example.wallet.shared.domain.exception.DomainException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StepUpPolicyTest {

    private static final UUID USER_ID = UUID.randomUUID();

    private final MfaVerifier mfaVerifier = mock(MfaVerifier.class);
    private final StepUpPolicy policy = new StepUpPolicy(mfaVerifier, new BigDecimal("10000.00"));

    @Test
    void amountBelowThresholdNeedsNoCodeEvenWith2fa() {
        assertThatCode(() -> policy.check(USER_ID, new BigDecimal("9999.99"), null))
                .doesNotThrowAnyException();
        then(mfaVerifier).should(never()).isEnabled(any());
    }

    @Test
    void usersWithout2faAreNotAffected() {
        given(mfaVerifier.isEnabled(USER_ID)).willReturn(false);

        assertThatCode(() -> policy.check(USER_ID, new BigDecimal("50000.00"), null))
                .doesNotThrowAnyException();
    }

    @Test
    void amountAtThresholdWith2faRequiresCode() {
        given(mfaVerifier.isEnabled(USER_ID)).willReturn(true);

        assertThatThrownBy(() -> policy.check(USER_ID, new BigDecimal("10000.00"), "  "))
                .isInstanceOf(MfaException.class)
                .extracting(ex -> ((DomainException) ex).getCode())
                .isEqualTo("MFA_REQUIRED");
        assertThatThrownBy(() -> policy.check(USER_ID, new BigDecimal("10000.00"), null))
                .extracting(ex -> ((DomainException) ex).getCode())
                .isEqualTo("MFA_REQUIRED");
    }

    @Test
    void wrongCodeIsInvalidAndRightCodePasses() {
        given(mfaVerifier.isEnabled(USER_ID)).willReturn(true);
        given(mfaVerifier.verify(USER_ID, "111111")).willReturn(false);
        given(mfaVerifier.verify(USER_ID, "222222")).willReturn(true);

        assertThatThrownBy(() -> policy.check(USER_ID, new BigDecimal("20000.00"), "111111"))
                .extracting(ex -> ((DomainException) ex).getCode())
                .isEqualTo("MFA_INVALID");
        assertThatCode(() -> policy.check(USER_ID, new BigDecimal("20000.00"), "222222"))
                .doesNotThrowAnyException();
    }

    @Test
    void thresholdShouldBeExposedForClients() {
        org.assertj.core.api.Assertions.assertThat(policy.threshold()).isEqualByComparingTo("10000.00");
    }

    @Test
    void nonPositiveThresholdShouldFailFast() {
        assertThatThrownBy(() -> new StepUpPolicy(mfaVerifier, BigDecimal.ZERO))
                .isInstanceOf(IllegalStateException.class);
    }
}
