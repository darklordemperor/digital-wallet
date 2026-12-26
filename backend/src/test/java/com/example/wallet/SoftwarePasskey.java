package com.example.wallet;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

/** What a phone or a security key does, in memory: makes a key pair, and signs challenges with it. */
class SoftwarePasskey {

    private static final int USER_PRESENT = 0x01;
    private static final int USER_VERIFIED = 0x04;
    private static final int HAS_KEY = 0x40;

    final byte[] id = new byte[16];
    private final KeyPair keys;
    /** A test changes these to be a bad device or a bad site. */
    String origin = "http://localhost:8088";

    String domain = "localhost";
    boolean verifiesUser = true;
    int counter = 1;

    SoftwarePasskey() throws GeneralSecurityException {
        new SecureRandom().nextBytes(id);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        keys = generator.generateKeyPair();
    }

    /** The answer to {@code navigator.credentials.create()}. */
    Map<String, Object> create(String challenge) throws GeneralSecurityException {
        ByteArrayOutputStream key = new ByteArrayOutputStream();
        key.writeBytes(new byte[16]);
        key.writeBytes(ByteBuffer.allocate(2).putShort((short) id.length).array());
        key.writeBytes(id);
        // CBOR map {1: 2 (EC), 3: -7 (ES256), -1: 1 (P-256), -2: x, -3: y}
        ECPublicKey publicKey = (ECPublicKey) keys.getPublic();
        key.writeBytes(HexFormat.of().parseHex("a5010203262001215820"));
        key.writeBytes(coordinate(publicKey.getW().getAffineX()));
        key.writeBytes(HexFormat.of().parseHex("225820"));
        key.writeBytes(coordinate(publicKey.getW().getAffineY()));
        byte[] deviceData = deviceData(HAS_KEY, key.toByteArray());

        // CBOR map {"fmt": "none", "attStmt": {}, "authData": bytes}
        ByteArrayOutputStream attestation = new ByteArrayOutputStream();
        attestation.writeBytes(HexFormat.of().parseHex("a363666d74646e6f6e656761747453746d74a068617574684461746158"));
        attestation.write(deviceData.length);
        attestation.writeBytes(deviceData);
        return answer(Map.of(
                "clientDataJSON", base64(page("webauthn.create", challenge)),
                "attestationObject", base64(attestation.toByteArray())));
    }

    /** The answer to {@code navigator.credentials.get()}. */
    Map<String, Object> sign(String challenge, String userHandle) throws GeneralSecurityException {
        byte[] page = page("webauthn.get", challenge);
        byte[] deviceData = deviceData(0, new byte[0]);
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(keys.getPrivate());
        signature.update(deviceData);
        signature.update(sha256(page));
        return answer(Map.of(
                "clientDataJSON", base64(page),
                "authenticatorData", base64(deviceData),
                "signature", base64(signature.sign()),
                "userHandle", userHandle));
    }

    private Map<String, Object> answer(Map<String, String> response) {
        return Map.of(
                "id", base64(id),
                "rawId", base64(id),
                "type", "public-key",
                "response", response,
                "clientExtensionResults", Map.of());
    }

    private byte[] page(String type, String challenge) {
        return ("{\"type\":\"" + type + "\",\"challenge\":\"" + challenge + "\",\"origin\":\"" + origin
                        + "\",\"crossOrigin\":false}")
                .getBytes(StandardCharsets.UTF_8);
    }

    private byte[] deviceData(int flags, byte[] key) throws GeneralSecurityException {
        return ByteBuffer.allocate(37 + key.length)
                .put(sha256(domain.getBytes(StandardCharsets.UTF_8)))
                .put((byte) (flags | USER_PRESENT | (verifiesUser ? USER_VERIFIED : 0)))
                .putInt(counter)
                .put(key)
                .array();
    }

    private static byte[] coordinate(BigInteger value) {
        byte[] bytes = value.toByteArray();
        byte[] result = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, result, 32 - length, length);
        return result;
    }

    private static byte[] sha256(byte[] value) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256").digest(value);
    }

    private static String base64(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
}
