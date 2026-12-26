package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.exception.PasskeyRejectedException;
import com.example.wallet.identity.domain.model.Passkey;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** Checks what the browser returns (WebAuthn). Everything that is wrong is a {@link PasskeyRejectedException}. */
public interface PasskeyVerifier {

    @SuppressWarnings("java:S6218") // never compared, so the arrays need no equals
    record NewPasskey(byte[] credentialId, byte[] publicKey, long signCount, boolean backedUp) {}

    record Use(Passkey passkey, long signCount, boolean backedUp) {}

    /** The domain that passkeys belong to. The browser offers them nowhere else, so a copy of this site gets none. */
    String domain();

    /** {@code challenge}: is this number one of ours, and not used yet? */
    NewPasskey verifyNew(String credentialJson, Predicate<byte[]> challenge);

    Use verifyUse(String credentialJson, Predicate<byte[]> challenge, Function<byte[], Optional<Passkey>> find);
}
