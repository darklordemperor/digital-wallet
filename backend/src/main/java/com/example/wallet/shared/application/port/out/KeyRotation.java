package com.example.wallet.shared.application.port.out;

/** A cipher whose key can be replaced while stored values still use the previous one. */
public interface KeyRotation {

    /** Whether a second key is configured, so that stored values may have to move to the current one. */
    boolean hasOtherKeys();

    /** What values encrypted with the current key start with. */
    String currentPrefix();

    /** The same value, encrypted with the current key. */
    String reencrypt(String stored);
}
