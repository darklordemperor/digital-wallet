package com.example.wallet.scheduling.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;

/** A scheduled-transfer request that is not allowed in the schedule's current state (422). */
public class ScheduledTransferStateException extends DomainException {

    public ScheduledTransferStateException(String code, String message) {
        super(code, message);
    }
}
