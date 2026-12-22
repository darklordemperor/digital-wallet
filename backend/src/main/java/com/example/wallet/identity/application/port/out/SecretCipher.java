package com.example.wallet.identity.application.port.out;

/** Encrypts small secrets (TOTP keys) for storage. Output is self-contained text (nonce + ciphertext). */
public interface SecretCipher {

    String encrypt(byte[] plaintext);

    byte[] decrypt(String ciphertext);
}
