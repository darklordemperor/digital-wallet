package com.example.wallet.identity.application.port.out;

import com.example.wallet.shared.application.port.out.KeyRotation;

/** Encrypts small secrets (TOTP keys) for storage. Output is self-contained text (nonce + ciphertext). */
public interface SecretCipher extends KeyRotation {

    String encrypt(byte[] plaintext);

    byte[] decrypt(String ciphertext);

    @Override
    default String reencrypt(String stored) {
        return encrypt(decrypt(stored));
    }
}
