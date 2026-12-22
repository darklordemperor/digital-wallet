package com.example.wallet.identity.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;
import java.time.Instant;

public class AccountLockedException extends DomainException {

    private final Instant lockedUntil;

    public AccountLockedException(Instant lockedUntil) {
        super("ACCOUNT_LOCKED", "Too many failed login attempts. Try again later.");
        this.lockedUntil = lockedUntil;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
