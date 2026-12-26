package com.example.wallet.identity.domain.model;

import java.time.Duration;

/** What a link in an email is for. A link for one purpose never works for another. */
public enum EmailLinkPurpose {
    /** Short, because it opens the account to whoever reads the email. */
    RESET_PASSWORD(Duration.ofMinutes(30)),
    VERIFY_EMAIL(Duration.ofDays(1));

    private final Duration validity;

    EmailLinkPurpose(Duration validity) {
        this.validity = validity;
    }

    public Duration validity() {
        return validity;
    }
}
