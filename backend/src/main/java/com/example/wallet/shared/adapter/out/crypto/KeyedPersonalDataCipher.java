package com.example.wallet.shared.adapter.out.crypto;

import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * AES-256-GCM for the values and HMAC-SHA256 for the index, each with its own sub-key. Both come from
 * {@code wallet.personal-data.key} (env {@code PII_ENCRYPTION_KEY}, base64 of at least 32 bytes). When that is blank
 * they come from the 2FA key, so no extra environment variable is required.
 *
 * <p>To replace the key, {@code PII_OTHER_KEYS} has the other one for a while and {@link AesGcm} reads both. The index
 * stays as it is: {@code PII_INDEX_KEY} must then hold the first key. Rows with an index from another key would not be
 * found, and the unique constraint would accept the same number twice.
 */
@Component
public class KeyedPersonalDataCipher implements PersonalDataCipher {

    private static final String ALGORITHM = "HmacSHA256";
    private static final String KEY_SETTING = "wallet.personal-data.key (PII_ENCRYPTION_KEY)";

    private final AesGcm aesGcm;
    private final byte[] indexKey;

    public KeyedPersonalDataCipher(
            @Value("${wallet.personal-data.key:}") String personalDataKey,
            @Value("${wallet.mfa.encryption-key:}") String mfaKey,
            @Value("${wallet.personal-data.other-keys:}") String otherPersonalDataKeys,
            @Value("${wallet.mfa.other-encryption-keys:}") String otherMfaKeys,
            @Value("${wallet.personal-data.index-key:}") String personalDataIndexKey) {
        byte[] master = EncryptionKeys.master(personalDataKey.isBlank() ? mfaKey : personalDataKey, KEY_SETTING);
        List<byte[]> others = new ArrayList<>(
                EncryptionKeys.masterList(otherPersonalDataKeys, "wallet.personal-data.other-keys (PII_OTHER_KEYS)"));
        if (personalDataKey.isBlank()) {
            others.addAll(
                    EncryptionKeys.masterList(otherMfaKeys, "wallet.mfa.other-encryption-keys (TOTP_OTHER_KEYS)"));
        }
        if (!others.isEmpty() && personalDataIndexKey.isBlank()) {
            throw new IllegalStateException("Set wallet.personal-data.index-key (PII_INDEX_KEY) to the first key before"
                    + " replacing the key of stored phone and account numbers");
        }
        this.aesGcm = new AesGcm(
                encryptionKey(master),
                others.stream().map(KeyedPersonalDataCipher::encryptionKey).toList());
        byte[] indexMaster = personalDataIndexKey.isBlank()
                ? master
                : EncryptionKeys.master(personalDataIndexKey, "wallet.personal-data.index-key (PII_INDEX_KEY)");
        this.indexKey = hmac(indexMaster, "digital-wallet/personal-data/index/v1");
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

    @Override
    public boolean hasOtherKeys() {
        return aesGcm.hasOtherKeys();
    }

    @Override
    public String currentPrefix() {
        return aesGcm.currentPrefix();
    }

    private static byte[] encryptionKey(byte[] master) {
        return hmac(master, "digital-wallet/personal-data/encryption/v1");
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
