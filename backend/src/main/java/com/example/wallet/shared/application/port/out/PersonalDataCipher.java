package com.example.wallet.shared.application.port.out;

/** Protects phone numbers, account numbers and other personal values that are stored in the database. */
public interface PersonalDataCipher extends KeyRotation {

    /** Encrypts with a random nonce: the same value gives different text each time. {@code null} stays {@code null}. */
    String encrypt(String value);

    String decrypt(String stored);

    /**
     * A keyed hash that is always the same for the same value, for lookups and unique constraints on encrypted columns.
     * Without the key it cannot be guessed by trying every phone number, unlike a plain hash.
     */
    String index(String value);

    @Override
    default String reencrypt(String stored) {
        return encrypt(decrypt(stored));
    }
}
