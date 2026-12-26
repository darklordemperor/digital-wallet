package com.example.wallet.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class IdleLimitTest {

    private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");
    private static final Duration LIMIT = Duration.ofMinutes(15);

    private final IdleLimit idle = new IdleLimit(LIMIT);

    @Test
    void reportShouldOnlyMoveTheLastActivityForwardAndNeverIntoTheFuture() {
        Instant known = NOW.minusSeconds(600);

        assertThat(idle.lastActive(known, Duration.ofSeconds(60), NOW)).isEqualTo(NOW.minusSeconds(60));
        assertThat(idle.lastActive(known, Duration.ofSeconds(900), NOW)).isEqualTo(known);
        assertThat(idle.lastActive(known, Duration.ofSeconds(-60), NOW)).isEqualTo(NOW);
    }

    @Test
    void limitsShouldEndExactlyAfterTheirTime() {
        assertThat(idle.isOver(NOW.minus(LIMIT), NOW)).isFalse();
        assertThat(idle.isOver(NOW.minus(LIMIT).minusMillis(1), NOW)).isTrue();
        assertThat(idle.wasSilentTooLong(NOW.minus(LIMIT.multipliedBy(2)), NOW)).isFalse();
        assertThat(idle.wasSilentTooLong(NOW.minus(LIMIT.multipliedBy(2)).minusMillis(1), NOW))
                .isTrue();
    }

    @Test
    void limitShouldBePositive() {
        assertThatThrownBy(() -> new IdleLimit(Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IdleLimit(Duration.ofSeconds(-1))).isInstanceOf(IllegalArgumentException.class);
    }
}
