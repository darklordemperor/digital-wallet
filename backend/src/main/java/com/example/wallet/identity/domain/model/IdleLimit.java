package com.example.wallet.identity.domain.model;

import java.time.Duration;
import java.time.Instant;

/**
 * Ends a session that nobody uses. The page renews its token by itself, so a renewal is no proof that somebody is
 * there: the page has to say how long the user has been idle. What it says cannot be checked, so this protects a
 * forgotten device, not against somebody who stole the token. That is the job of the longest session time and of the
 * detection of reused tokens.
 */
public record IdleLimit(Duration limit) {

    public IdleLimit {
        if (limit.isNegative() || limit.isZero()) {
            throw new IllegalArgumentException("The idle limit must be positive");
        }
    }

    /** When the user was last active. Never in the future and never earlier than known already. */
    public Instant lastActive(Instant known, Duration reportedIdle, Instant now) {
        Instant reported = now.minus(reportedIdle.isNegative() ? Duration.ZERO : reportedIdle);
        return reported.isAfter(known) ? reported : known;
    }

    public boolean isOver(Instant lastActive, Instant now) {
        return lastActive.plus(limit).isBefore(now);
    }

    /**
     * Without any word from the page for this long, the session is over whatever the page says now. An open page
     * reports at least every ten minutes while the user is active, so twice the limit leaves room for a pause.
     */
    public boolean wasSilentTooLong(Instant known, Instant now) {
        return isOver(known.plus(limit), now);
    }
}
