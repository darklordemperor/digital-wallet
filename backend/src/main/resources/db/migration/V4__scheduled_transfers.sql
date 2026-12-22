-- Phase 3: scheduled (one-off or recurring) transfers.
-- Each run goes through the normal transfer path with a deterministic idempotency key per occurrence,
-- so a run that is retried after a crash can never debit twice.
CREATE TABLE scheduled_transfers (
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    owner_user_id   UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    recipient_email VARCHAR(255)   NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    note            VARCHAR(255),
    frequency       VARCHAR(10)    NOT NULL,
    -- Anchor for recurrence: occurrence k is start_at + k * frequency (no drift for month-end dates).
    start_at        TIMESTAMPTZ    NOT NULL,
    next_run_at     TIMESTAMPTZ,
    status          VARCHAR(10)    NOT NULL DEFAULT 'ACTIVE',
    run_count       INTEGER        NOT NULL DEFAULT 0,
    last_run_at     TIMESTAMPTZ,
    last_error_code VARCHAR(50),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT scheduled_transfers_amount_positive_check CHECK (amount > 0),
    CONSTRAINT scheduled_transfers_frequency_check CHECK (frequency IN ('ONCE', 'DAILY', 'WEEKLY', 'MONTHLY')),
    CONSTRAINT scheduled_transfers_status_check
        CHECK (status IN ('ACTIVE', 'PAUSED', 'CANCELLED', 'COMPLETED', 'FAILED')),
    CONSTRAINT scheduled_transfers_run_count_check CHECK (run_count >= 0),
    CONSTRAINT scheduled_transfers_active_has_next_run_check CHECK (status <> 'ACTIVE' OR next_run_at IS NOT NULL)
);

CREATE INDEX idx_scheduled_transfers_owner ON scheduled_transfers (owner_user_id, created_at DESC);
CREATE INDEX idx_scheduled_transfers_due ON scheduled_transfers (next_run_at) WHERE status = 'ACTIVE';
