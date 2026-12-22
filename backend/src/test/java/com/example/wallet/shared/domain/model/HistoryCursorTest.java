package com.example.wallet.shared.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.shared.domain.exception.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HistoryCursorTest {

    @Test
    void shouldRoundTripWithMicrosecondPrecision() {
        HistoryCursor cursor = new HistoryCursor(Instant.parse("2026-12-19T05:09:33.123456Z"), UUID.randomUUID());

        assertThat(HistoryCursor.decode(cursor.encode())).isEqualTo(cursor);
        assertThat(cursor.encode()).doesNotContain("=", "+", "/");
    }

    @Test
    void blankCursorMeansFirstPage() {
        assertThat(HistoryCursor.decode(null)).isNull();
        assertThat(HistoryCursor.decode("  ")).isNull();
    }

    @Test
    void malformedCursorsShouldBeRejectedAsInvalidInput() {
        String noSeparator = b64("2026-12-19T05:09:33Z");
        String badDate = b64("yesterday|" + UUID.randomUUID());
        String badUuid = b64("2026-12-19T05:09:33Z|nope");

        for (String bad : new String[] {"%%%", noSeparator, badDate, badUuid, "a".repeat(200)}) {
            assertThatThrownBy(() -> HistoryCursor.decode(bad))
                    .isInstanceOf(InvalidInputException.class)
                    .hasMessage("Invalid cursor");
        }
    }

    private static String b64(String raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
