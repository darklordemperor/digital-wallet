package com.example.wallet.audit.adapter.out.crypto;

import com.example.wallet.audit.application.port.out.AuditChainHasher;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * HMAC-SHA256 audit chain. Uses {@code wallet.audit-chain.key} (AUDIT_CHAIN_KEY, base64 of >= 32 bytes) when
 * set; otherwise derives a separate sub-key from the MFA encryption key (HMAC(mfaKey, label)), so the same
 * secret is never used for two purposes and no extra environment variable is required.
 */
@Component
public class HmacAuditChainHasher implements AuditChainHasher {

    private static final String ALGORITHM = "HmacSHA256";
    private static final byte[] DERIVATION_LABEL = "digital-wallet/audit-chain/v1".getBytes(StandardCharsets.UTF_8);
    private static final byte[] GENESIS = new byte[32];

    private final SecretKeySpec key;

    public HmacAuditChainHasher(
            @Value("${wallet.audit-chain.key:}") String chainKey,
            @Value("${wallet.mfa.encryption-key:}") String mfaKey,
            @Value("${wallet.mfa.other-encryption-keys:}") String otherMfaKeys) {
        byte[] raw;
        if (!chainKey.isBlank()) {
            raw = decode(chainKey, "wallet.audit-chain.key");
            if (raw.length < 32) {
                throw new IllegalStateException("wallet.audit-chain.key (AUDIT_CHAIN_KEY) must be >= 32 bytes");
            }
        } else {
            if (!otherMfaKeys.isBlank()) {
                // With a new 2FA key the derived key would change, and every sealed row would look falsified.
                throw new IllegalStateException("Set wallet.audit-chain.key (AUDIT_CHAIN_KEY) to the derived key before"
                        + " replacing TOTP_ENCRYPTION_KEY; scripts/rotate-key.ps1 does it");
            }
            raw = hmac(new SecretKeySpec(decode(mfaKey, "wallet.mfa.encryption-key"), ALGORITHM), DERIVATION_LABEL);
        }
        this.key = new SecretKeySpec(raw, ALGORITHM);
    }

    @Override
    public byte[] hash(byte[] prevHash, byte[] canonicalRow) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            mac.update(prevHash == null ? GENESIS : prevHash);
            return mac.doFinal(canonicalRow);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Audit chain hashing failed", ex);
        }
    }

    private static byte[] hmac(SecretKeySpec spec, byte[] data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(spec);
            return mac.doFinal(data);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Audit chain key derivation failed", ex);
        }
    }

    private static byte[] decode(String base64, String property) {
        try {
            byte[] raw = Base64.getDecoder().decode(base64.trim());
            if (raw.length == 0) {
                throw new IllegalStateException(property + " is required for the audit chain");
            }
            return raw;
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(property + " must be base64", ex);
        }
    }
}
