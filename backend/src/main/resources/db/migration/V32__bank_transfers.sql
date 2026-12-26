CREATE SCHEMA interbank;

-- Money on its way to another bank. It has left the wallet in the same transaction that created the row; from then on
-- the two systems have to agree, which no database transaction can do for them.
CREATE TABLE interbank.bank_transfers (
    -- Also the number that the other bank gets, so it recognizes a repeated order.
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    wallet_id       UUID           NOT NULL,
    user_id         UUID           NOT NULL,
    idempotency_key VARCHAR(128)   NOT NULL,
    request_hash    VARCHAR(64)    NOT NULL,
    -- Encrypted.
    account_number  TEXT           NOT NULL,
    account_display VARCHAR(64)    NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    note            VARCHAR(255),
    -- PENDING: the other bank has not given a final answer yet. Both others are final.
    status          VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    failure_reason  VARCHAR(255),
    attempts        INTEGER        NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    finished_at     TIMESTAMPTZ,
    CONSTRAINT bank_transfers_idempotency_unique UNIQUE (wallet_id, idempotency_key),
    CONSTRAINT bank_transfers_encrypted_check CHECK (account_number ~ '^v(1|2:[0-9a-f]{8}):'),
    CONSTRAINT bank_transfers_amount_check CHECK (amount > 0),
    CONSTRAINT bank_transfers_status_check CHECK (status IN ('PENDING', 'COMPLETED', 'REFUNDED')),
    CONSTRAINT bank_transfers_finished_check CHECK ((status = 'PENDING') = (finished_at IS NULL))
);

CREATE INDEX idx_bank_transfers_due ON interbank.bank_transfers (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX idx_bank_transfers_wallet ON interbank.bank_transfers (wallet_id, created_at DESC);
CREATE INDEX idx_bank_transfers_user ON interbank.bank_transfers (user_id, created_at DESC);
CREATE INDEX idx_bank_transfers_finished ON interbank.bank_transfers (finished_at) WHERE status = 'COMPLETED';

-- Two new kinds of entries: money that leaves the system, and that comes back. Each has only one side, like a top-up.
-- NOT VALID: the existing rows are checked by the next migration, which does not block writes meanwhile.
ALTER TABLE ledger.ledger_entries DROP CONSTRAINT ledger_entries_type_direction_check;
ALTER TABLE ledger.ledger_entries ADD CONSTRAINT ledger_entries_type_direction_check CHECK (
    (entry_type = 'TOPUP'        AND direction = 'CREDIT' AND reference_type = 'TOPUP') OR
    (entry_type = 'TRANSFER_IN'  AND direction = 'CREDIT' AND reference_type = 'TRANSFER') OR
    (entry_type = 'TRANSFER_OUT' AND direction = 'DEBIT'  AND reference_type = 'TRANSFER') OR
    (entry_type = 'REVERSAL_IN'  AND direction = 'CREDIT' AND reference_type = 'REVERSAL') OR
    (entry_type = 'REVERSAL_OUT' AND direction = 'DEBIT'  AND reference_type = 'REVERSAL') OR
    (entry_type = 'BANK_OUT'     AND direction = 'DEBIT'  AND reference_type = 'BANK_OUT') OR
    (entry_type = 'BANK_REFUND'  AND direction = 'CREDIT' AND reference_type = 'BANK_REFUND')
) NOT VALID;
