package com.example.wallet.audit.adapter.out.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class HmacAuditChainHasherTest {

    private static final String MFA_KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final byte[] ROW = "v1|1:1".getBytes(StandardCharsets.UTF_8);

    @Test
    void derivedKeyShouldBeStableAndDifferFromAnExplicitKey() {
        HmacAuditChainHasher derived = new HmacAuditChainHasher("", MFA_KEY, "");
        HmacAuditChainHasher again = new HmacAuditChainHasher("", MFA_KEY, "");
        HmacAuditChainHasher explicit = new HmacAuditChainHasher(MFA_KEY, MFA_KEY, "");

        assertThat(derived.hash(null, ROW)).hasSize(32).isEqualTo(again.hash(null, ROW));
        assertThat(explicit.hash(null, ROW)).isNotEqualTo(derived.hash(null, ROW));
    }

    @Test
    void previousHashShouldChangeTheResult() {
        HmacAuditChainHasher hasher = new HmacAuditChainHasher("", MFA_KEY, "");
        byte[] genesis = hasher.hash(null, ROW);

        assertThat(hasher.hash(genesis, ROW)).isNotEqualTo(genesis);
        assertThat(hasher.hash(new byte[32], ROW)).as("genesis = 32 zero bytes").isEqualTo(genesis);
    }

    @Test
    void shortOrMissingKeysShouldFailFast() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new HmacAuditChainHasher(shortKey, MFA_KEY, ""))
                .hasMessageContaining(">= 32 bytes");
        assertThatThrownBy(() -> new HmacAuditChainHasher("", "", "")).hasMessageContaining("required");
        assertThatThrownBy(() -> new HmacAuditChainHasher("not base64!", MFA_KEY, ""))
                .hasMessageContaining("base64");
    }

    @Test
    void replacingTheMfaKeyShouldNeedAnExplicitChainKey() {
        assertThatThrownBy(() -> new HmacAuditChainHasher("", MFA_KEY, MFA_KEY))
                .hasMessageContaining("AUDIT_CHAIN_KEY");
        assertThatNoException().isThrownBy(() -> new HmacAuditChainHasher(MFA_KEY, MFA_KEY, MFA_KEY));
    }
}
