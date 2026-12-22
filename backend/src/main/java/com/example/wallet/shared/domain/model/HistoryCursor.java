package com.example.wallet.shared.domain.model;

import com.example.wallet.shared.domain.exception.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;

/**
 * Keyset position in the history feed: the {@code (created_at, id)} of the last row a client has seen.
 * Rows are ordered newest first, so the next page holds rows strictly "older" than this pair.
 *
 * <p>Encoded as opaque URL-safe base64 so clients do not depend on its shape. It carries no secret:
 * a forged cursor only moves the position inside the caller's own wallet.
 */
public record HistoryCursor(Instant createdAt, UUID id) {

    private static final int MAX_ENCODED_LENGTH = 128;

    public String encode() {
        String raw = createdAt + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** Returns {@code null} for a blank cursor (first page). */
    public static HistoryCursor decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return null;
        }
        if (encoded.length() > MAX_ENCODED_LENGTH) {
            throw new InvalidInputException("Invalid cursor");
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            int separator = raw.indexOf('|');
            if (separator < 0) {
                throw new InvalidInputException("Invalid cursor");
            }
            return new HistoryCursor(
                    Instant.parse(raw.substring(0, separator)), UUID.fromString(raw.substring(separator + 1)));
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            if (ex instanceof InvalidInputException invalid) {
                throw invalid;
            }
            throw new InvalidInputException("Invalid cursor");
        }
    }
}
