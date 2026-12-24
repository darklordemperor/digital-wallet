package com.example.wallet.shared.adapter.out.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM with a random 12-byte nonce per value. Stored form: {@code v2:<key id>:} + base64(nonce ||
 * ciphertext+tag). The key id says which key opens the value, so a key can be replaced while old values still exist:
 * the first key encrypts, all of them decrypt. Values from before key ids start with {@code v1:}; they are tried with
 * every key, and GCM's tag tells which one is right.
 */
public final class AesGcm {

    public static final String LEGACY_PREFIX = "v1:";
    private static final String PREFIX = "v2:";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private record Key(String prefix, SecretKeySpec spec) {}

    private final List<Key> keys = new ArrayList<>();
    private final SecureRandom random = new SecureRandom();

    public AesGcm(byte[] key) {
        this(key, List.of());
    }

    public AesGcm(byte[] key, List<byte[]> otherKeys) {
        keys.add(toKey(key));
        otherKeys.forEach(other -> keys.add(toKey(other)));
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
            cipher.init(Cipher.ENCRYPT_MODE, keys.getFirst().spec(), new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData);
            byte[] sealed = cipher.doFinal(plaintext);
            byte[] out = ByteBuffer.allocate(nonce.length + sealed.length)
                    .put(nonce)
                    .put(sealed)
                    .array();
            return currentPrefix() + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Encryption failed", ex);
        }
    }

    public byte[] decrypt(String stored) {
        return decrypt(stored, new byte[0]);
    }

    public byte[] decrypt(String stored, byte[] associatedData) {
        boolean legacy = stored.startsWith(LEGACY_PREFIX);
        if (!legacy && !stored.startsWith(PREFIX)) {
            throw new IllegalStateException("Unknown encrypted format");
        }
        byte[] all = Base64.getDecoder().decode(stored.substring(stored.lastIndexOf(':') + 1));
        GeneralSecurityException failure = null;
        for (Key key : keys) {
            if (legacy || stored.startsWith(key.prefix())) {
                try {
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(Cipher.DECRYPT_MODE, key.spec(), new GCMParameterSpec(TAG_BITS, all, 0, NONCE_BYTES));
                    cipher.updateAAD(associatedData);
                    return cipher.doFinal(all, NONCE_BYTES, all.length - NONCE_BYTES);
                } catch (GeneralSecurityException ex) {
                    failure = ex;
                }
            }
        }
        throw new IllegalStateException("Decryption failed: wrong key or changed data", failure);
    }

    /** What every value encrypted now starts with. Stored values that start differently use an older key or format. */
    public String currentPrefix() {
        return keys.getFirst().prefix();
    }

    public boolean hasOtherKeys() {
        return keys.size() > 1;
    }

    private static Key toKey(byte[] key) {
        if (key.length != 32) {
            throw new IllegalArgumentException("An AES-256 key has exactly 32 bytes");
        }
        try {
            // Eight digits of a hash: enough to tell our keys apart, and no help in guessing one.
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            sha256.update("digital-wallet/key-id".getBytes(StandardCharsets.UTF_8));
            String id = HexFormat.of().formatHex(sha256.digest(key), 0, 4);
            return new Key(PREFIX + id + ":", new SecretKeySpec(key, "AES"));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
