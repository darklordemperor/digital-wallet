package com.example.wallet.shared.adapter.out.crypto;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** AES-256-GCM with a random 12-byte nonce per value. Stored form: {@code v1:} + base64(nonce || ciphertext+tag). */
public final class AesGcm {

    public static final String PREFIX = "v1:";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public AesGcm(byte[] key) {
        if (key.length != 32) {
            throw new IllegalArgumentException("An AES-256 key has exactly 32 bytes");
        }
        this.key = new SecretKeySpec(key, "AES");
    }

    public String encrypt(byte[] plaintext) {
        return encrypt(plaintext, new byte[0]);
    }

    /** {@code associatedData} is not in the result, but decryption fails unless it is the same. */
    public String encrypt(byte[] plaintext, byte[] associatedData) {
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData);
            byte[] sealed = cipher.doFinal(plaintext);
            byte[] out = ByteBuffer.allocate(nonce.length + sealed.length)
                    .put(nonce)
                    .put(sealed)
                    .array();
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Encryption failed", ex);
        }
    }

    public byte[] decrypt(String stored) {
        return decrypt(stored, new byte[0]);
    }

    public byte[] decrypt(String stored, byte[] associatedData) {
        if (!stored.startsWith(PREFIX)) {
            throw new IllegalStateException("Unknown encrypted format");
        }
        try {
            byte[] all = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, all, 0, NONCE_BYTES));
            cipher.updateAAD(associatedData);
            return cipher.doFinal(all, NONCE_BYTES, all.length - NONCE_BYTES);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Decryption failed: wrong key or changed data", ex);
        }
    }
}
