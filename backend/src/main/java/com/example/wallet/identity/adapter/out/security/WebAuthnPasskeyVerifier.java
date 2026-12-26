package com.example.wallet.identity.adapter.out.security;

import com.example.wallet.identity.application.port.out.PasskeyVerifier;
import com.example.wallet.identity.domain.exception.PasskeyRejectedException;
import com.example.wallet.identity.domain.model.Passkey;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.AttestedCredentialDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.AuthenticationData;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.CollectedClientData;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.Challenge;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.verifier.exception.VerificationException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The library checks the signature, the challenge, the origin of the page, the domain, the counter, and that the device
 * verified its user (fingerprint, face or PIN).
 */
@Component
class WebAuthnPasskeyVerifier implements PasskeyVerifier {

    private static final Logger log = LoggerFactory.getLogger(WebAuthnPasskeyVerifier.class);

    /** The device must be unlocked by its user. This makes a passkey two factors: the device, and body or PIN. */
    private static final boolean USER_VERIFICATION_REQUIRED = true;

    private static final List<PublicKeyCredentialParameters> ALGORITHMS = List.of(
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256),
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.RS256));

    private final ObjectConverter converter = new ObjectConverter();
    // "Non strict": does not check who made the device. Banks can require certain devices, we accept all.
    private final WebAuthnManager webAuthn = WebAuthnManager.createNonStrictWebAuthnManager(converter);
    private final AttestedCredentialDataConverter keys = new AttestedCredentialDataConverter(converter);
    private final Set<Origin> origins;
    private final String domain;

    WebAuthnPasskeyVerifier(
            @Value("${wallet.public-url}") String publicUrl, @Value("${wallet.passkeys.origins}") Set<String> origins) {
        this.domain = URI.create(publicUrl).getHost();
        this.origins = origins.stream().map(Origin::new).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public String domain() {
        return domain;
    }

    @Override
    public NewPasskey verifyNew(String credentialJson, Predicate<byte[]> challenge) {
        try {
            RegistrationData data = parse(webAuthn::parseRegistrationResponseJSON, credentialJson);
            webAuthn.verify(
                    data,
                    new RegistrationParameters(
                            server(data.getCollectedClientData(), challenge), ALGORITHMS, USER_VERIFICATION_REQUIRED));
            var device = data.getAttestationObject().getAuthenticatorData();
            return new NewPasskey(
                    device.getAttestedCredentialData().getCredentialId(),
                    keys.convert(device.getAttestedCredentialData()),
                    device.getSignCount(),
                    device.isFlagBS());
        } catch (VerificationException | IllegalArgumentException ex) {
            throw rejected(ex);
        }
    }

    @Override
    public Use verifyUse(String credentialJson, Predicate<byte[]> challenge, Function<byte[], Optional<Passkey>> find) {
        try {
            AuthenticationData data = parse(webAuthn::parseAuthenticationResponseJSON, credentialJson);
            ServerProperty server = server(data.getCollectedClientData(), challenge);
            Passkey passkey = find.apply(data.getCredentialId())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown passkey"));
            requireOwner(data.getUserHandle(), passkey.userId());
            var stored = new CredentialRecordImpl(
                    null,
                    null,
                    null,
                    null,
                    passkey.signCount(),
                    keys.convert(passkey.publicKey()),
                    null,
                    null,
                    null,
                    null);
            webAuthn.verify(data, new AuthenticationParameters(server, stored, null, USER_VERIFICATION_REQUIRED));
            return new Use(
                    passkey,
                    data.getAuthenticatorData().getSignCount(),
                    data.getAuthenticatorData().isFlagBS());
        } catch (VerificationException | IllegalArgumentException ex) {
            throw rejected(ex);
        }
    }

    /** With missing parts the library fails in many ways, also with a NullPointerException. All mean the same here. */
    @SuppressWarnings("java:S2221")
    private static <T> T parse(Function<String, T> parser, String json) {
        try {
            return parser.apply(json);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Not an answer of a device", ex);
        }
    }

    private ServerProperty server(CollectedClientData page, Predicate<byte[]> challenge) {
        Challenge signed = page == null ? null : page.getChallenge();
        if (signed == null || !challenge.test(signed.getValue())) {
            throw new IllegalArgumentException("Unknown, expired or used challenge");
        }
        return new ServerProperty(origins, domain, new DefaultChallenge(signed.getValue()));
    }

    /** The device also stores the id that it was given for the user. */
    private static void requireOwner(byte[] userHandle, UUID userId) {
        if (userHandle == null || userHandle.length != 16) {
            throw new IllegalArgumentException("No user in the answer");
        }
        ByteBuffer id = ByteBuffer.wrap(userHandle);
        if (!new UUID(id.getLong(), id.getLong()).equals(userId)) {
            throw new IllegalArgumentException("The passkey belongs to another user");
        }
    }

    private static PasskeyRejectedException rejected(RuntimeException ex) {
        log.warn("Passkey rejected: {}: {}", ex.getClass().getSimpleName(), ex.getMessage());
        return new PasskeyRejectedException();
    }
}
