package com.example.wallet.shared.adapter.out.crypto;

import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * AES-256-GCM for the values and HMAC-SHA256 for the index, each with its own sub-key. Both come from
 * {@code wallet.personal-data.key} (env {@code PII_ENCRYPTION_KEY}, base64 of at least 32 bytes). When that is blank
 * they come from the 2FA key, so no extra environment variable is required. Changing the key makes stored values
 * unreadable.
 */
@Component
public class KeyedPersonalDataCipher implements PersonalDataCipher {

    private static final String ALGORITHM = "HmacSHA256";

    private final AesGcm aesGcm;
    private final byte[] indexKey;

    public KeyedPersonalDataCipher(
            @Value("${wallet.personal-data.key:}") String personalDataKey,
            @Value("${wallet.mfa.encryption-key:}") String mfaKey) {
        byte[] master = decode(personalDataKey.isBlank() ? mfaKey : personalDataKey);
        this.aesGcm = new AesGcm(hmac(master, "digital-wallet/personal-data/encryption/v1"));
        this.indexKey = hmac(master, "digital-wallet/personal-data/index/v1");
    }

    @Override
    public String encrypt(String value) {
        return value == null ? null : aesGcm.encrypt(value.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String decrypt(String stored) {
        return stored == null ? null : new String(aesGcm.decrypt(stored), StandardCharsets.UTF_8);
    }

    @Override
    public String index(String value) {
        return HexFormat.of().formatHex(hmac(indexKey, value));
    }

    private static byte[] decode(String base64) {
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(base64.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("wallet.personal-data.key (PII_ENCRYPTION_KEY) must be base64", ex);
        }
        if (raw.length < 32) {
            throw new IllegalStateException("wallet.personal-data.key (PII_ENCRYPTION_KEY) must be >= 32 bytes");
        }
        return raw;
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Personal data hashing failed", ex);
        }
    }
}
