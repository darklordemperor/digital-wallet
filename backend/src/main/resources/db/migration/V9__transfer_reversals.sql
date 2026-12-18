-- V9__transfer_reversals.sql
-- Admin reversal of a completed transfer. The original ledger rows are never changed: the reversal adds
-- compensating rows (REVERSAL_OUT on the original recipient, REVERSAL_IN on the original sender).

CREATE TABLE transfer_reversals (
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    transfer_id     UUID           NOT NULL REFERENCES transfers(id) ON DELETE RESTRICT,
    admin_user_id   UUID           NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    idempotency_key VARCHAR(128)   NOT NULL,
    request_hash    VARCHAR(64)    NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    reason          VARCHAR(255)   NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    -- A transfer can be reversed once.
    CONSTRAINT transfer_reversals_transfer_unique UNIQUE (transfer_id),
    CONSTRAINT transfer_reversals_idempotency_unique UNIQUE (admin_user_id, idempotency_key),
    CONSTRAINT transfer_reversals_amount_positive_check CHECK (amount > 0)
);

ALTER TABLE transfers DROP CONSTRAINT transfers_status_check;
ALTER TABLE transfers
    ADD CONSTRAINT transfers_status_check CHECK (status IN ('COMPLETED', 'REVERSED'));

ALTER TABLE ledger_entries DROP CONSTRAINT ledger_entries_type_direction_check;
ALTER TABLE ledger_entries ADD CONSTRAINT ledger_entries_type_direction_check CHECK (
    (entry_type = 'TOPUP'        AND direction = 'CREDIT' AND reference_type = 'TOPUP') OR
    (entry_type = 'TRANSFER_IN'  AND direction = 'CREDIT' AND reference_type = 'TRANSFER') OR
    (entry_type = 'TRANSFER_OUT' AND direction = 'DEBIT'  AND reference_type = 'TRANSFER') OR
    (entry_type = 'REVERSAL_IN'  AND direction = 'CREDIT' AND reference_type = 'REVERSAL') OR
    (entry_type = 'REVERSAL_OUT' AND direction = 'DEBIT'  AND reference_type = 'REVERSAL')
);
