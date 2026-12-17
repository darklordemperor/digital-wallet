package com.example.wallet.domain.exception;

public class IdempotencyKeyConflictException extends DomainException {

    public IdempotencyKeyConflictException(String idempotencyKey) {
        super(
                "IDEMPOTENCY_KEY_CONFLICT",
                "Idempotency-Key '" + idempotencyKey + "' was already used with a different request payload.");
    }
}
