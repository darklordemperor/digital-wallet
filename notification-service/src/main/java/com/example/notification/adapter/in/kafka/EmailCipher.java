package com.example.notification.adapter.in.kafka;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Opens the emails the wallet encrypted for this service; the format is in the schema of wallet.email.requested. */
@Component
class EmailCipher {

    private static final String PREFIX = "v1:";
    private static final int NONCE_BYTES = 12;

    private final SecretKeySpec key;

    EmailCipher(@Value("${notification.message-encryption-key:}") String base64Key) {
        this.key = new SecretKeySpec(decode(base64Key), "AES");
    }

    String decrypt(UUID userId, String content) {
        if (!content.startsWith(PREFIX)) {
            throw new IllegalArgumentException("Unknown format of an encrypted email");
        }
        try {
            byte[] all = Base64.getDecoder().decode(content.substring(PREFIX.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, all, 0, NONCE_BYTES));
            cipher.updateAAD(userId.toString().getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(all, NONCE_BYTES, all.length - NONCE_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalArgumentException("Email cannot be decrypted: another key, another user or changed", ex);
        }
    }

    private static byte[] decode(String base64Key) {
        try {
            byte[] raw = Base64.getDecoder().decode(base64Key.trim());
            if (raw.length == 32) {
                return raw;
            }
        } catch (IllegalArgumentException ex) {
            // Same message below, without quoting the key.
        }
        throw new IllegalStateException(
                "notification.message-encryption-key (MESSAGE_ENCRYPTION_KEY) must be base64 of 32 bytes");
    }
}
