package com.example.wallet.identity.adapter.out.security;

import com.example.wallet.identity.application.port.out.SecretCipher;
import com.example.wallet.shared.adapter.out.crypto.AesGcm;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Encrypts TOTP secrets with {@link AesGcm}. The key comes from {@code wallet.mfa.encryption-key} (env
 * {@code TOTP_ENCRYPTION_KEY}, base64 of 32 bytes); the app refuses to start without a valid one.
 */
@Component
public class AesGcmSecretCipher implements SecretCipher {

    private final AesGcm aesGcm;

    public AesGcmSecretCipher(@Value("${wallet.mfa.encryption-key:}") String base64Key) {
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("wallet.mfa.encryption-key must be base64", ex);
        }
        if (raw.length != 32) {
            throw new IllegalStateException(
                    "wallet.mfa.encryption-key (TOTP_ENCRYPTION_KEY) must be base64 of exactly 32 bytes");
        }
        this.aesGcm = new AesGcm(raw);
    }

    @Override
    public String encrypt(byte[] plaintext) {
        return aesGcm.encrypt(plaintext);
    }

    @Override
    public byte[] decrypt(String stored) {
        return aesGcm.decrypt(stored);
    }
}
