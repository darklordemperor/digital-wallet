package com.example.wallet.identity.application.usecase;

import java.util.List;

/**
 * What the browser needs for {@code navigator.credentials.create()} and {@code get()}, in the JSON form of the WebAuthn
 * standard: bytes are base64url without padding.
 */
public final class PasskeyOptions {

    private PasskeyOptions() {}

    public record Creation(
            RelyingParty rp,
            PasskeyUser user,
            String challenge,
            List<KeyType> pubKeyCredParams,
            long timeout,
            List<Descriptor> excludeCredentials,
            Selection authenticatorSelection,
            String attestation) {}

    public record Request(String challenge, long timeout, String rpId, String userVerification) {}

    public record RelyingParty(String id, String name) {}

    public record PasskeyUser(String id, String name, String displayName) {}

    public record KeyType(String type, int alg) {}

    public record Descriptor(String type, String id) {}

    public record Selection(String residentKey, String userVerification) {}
}
