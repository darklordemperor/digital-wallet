package com.example.wallet.payment.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Stripe-style HMAC-SHA256 webhook signature ({@code t=<epochSec>,v1=<hex>}) with timestamp replay window.
 */
public final class WebhookSignature {

    private static final String HMAC_ALGO = "HmacSHA256";

    private WebhookSignature() {}

    public static String sign(String secret, long timestampSeconds, String payload) {
        String macHex = hmacHex(secret, timestampSeconds + "." + payload);
        return "t=" + timestampSeconds + ",v1=" + macHex;
    }

    public static boolean verify(
            String secret, String signatureHeader, String payload, Instant now, Duration tolerance) {
        if (secret == null || secret.isBlank() || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        Long timestamp = null;
        String providedSig = null;
        for (String part : signatureHeader.split(",")) {
            String trimmed = part.trim();
            if (trimmed.startsWith("t=")) {
                try {
                    timestamp = Long.parseLong(trimmed.substring(2));
                } catch (NumberFormatException ex) {
                    return false;
                }
            } else if (trimmed.startsWith("v1=")) {
                providedSig = trimmed.substring(3);
            }
        }
        if (timestamp == null || providedSig == null || providedSig.isBlank()) {
            return false;
        }
        long ageSeconds = Math.abs(now.getEpochSecond() - timestamp);
        if (ageSeconds > tolerance.toSeconds()) {
            return false;
        }
        String expectedSig = hmacHex(secret, timestamp + "." + payload);
        return MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8), providedSig.getBytes(StandardCharsets.UTF_8));
    }

    private static String hmacHex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
            byte[] bytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }
}
