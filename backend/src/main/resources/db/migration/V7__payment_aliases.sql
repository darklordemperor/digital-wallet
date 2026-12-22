-- V7__payment_aliases.sql
-- Mock PromptPay: users link a phone number or a bank account to their wallet, others pay to that alias.

CREATE TABLE payment_aliases (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    wallet_id   UUID        NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    alias_type  VARCHAR(20) NOT NULL,
    bank_code   CHAR(3),
    alias_value VARCHAR(20) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT payment_aliases_type_check CHECK (alias_type IN ('PROMPTPAY_PHONE', 'BANK_ACCOUNT')),
    CONSTRAINT payment_aliases_bank_code_check CHECK (
        (alias_type = 'BANK_ACCOUNT' AND bank_code ~ '^[0-9]{3}$') OR
        (alias_type = 'PROMPTPAY_PHONE' AND bank_code IS NULL)
    ),
    CONSTRAINT payment_aliases_value_digits_check CHECK (alias_value ~ '^[0-9]{6,20}$'),
    -- One owner per phone number / account; NULLS NOT DISTINCT so two phone rows (bank_code NULL) collide.
    CONSTRAINT payment_aliases_unique UNIQUE NULLS NOT DISTINCT (alias_type, bank_code, alias_value)
);

CREATE INDEX idx_payment_aliases_wallet ON payment_aliases (wallet_id);

CREATE TABLE saved_recipients (
    id             UUID         PRIMARY KEY DEFAULT uuidv7(),
    owner_user_id  UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    recipient_type VARCHAR(20)  NOT NULL,
    bank_code      CHAR(3),
    recipient_value VARCHAR(255) NOT NULL,
    nickname       VARCHAR(60)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT saved_recipients_type_check CHECK (recipient_type IN ('PROMPTPAY_PHONE', 'BANK_ACCOUNT')),
    CONSTRAINT saved_recipients_bank_code_check CHECK (
        (recipient_type = 'BANK_ACCOUNT' AND bank_code IS NOT NULL) OR
        (recipient_type = 'PROMPTPAY_PHONE' AND bank_code IS NULL)
    ),
    CONSTRAINT saved_recipients_unique
        UNIQUE NULLS NOT DISTINCT (owner_user_id, recipient_type, bank_code, recipient_value)
);

CREATE INDEX idx_saved_recipients_owner ON saved_recipients (owner_user_id, created_at DESC);

-- What the sender typed, masked (e.g. "KBANK xxx-x-x4567-x"); NULL for transfers addressed by email.
-- History shows it instead of the recipient's email, so paying by alias never reveals the email.
ALTER TABLE transfers ADD COLUMN recipient_display VARCHAR(100);

-- Scheduled transfers can target an alias too. recipient_email becomes the generic recipient_value.
ALTER TABLE scheduled_transfers RENAME COLUMN recipient_email TO recipient_value;
ALTER TABLE scheduled_transfers
    ADD COLUMN recipient_type      VARCHAR(20) NOT NULL DEFAULT 'EMAIL',
    ADD COLUMN recipient_bank_code CHAR(3),
    ADD CONSTRAINT scheduled_transfers_recipient_type_check
        CHECK (recipient_type IN ('EMAIL', 'PROMPTPAY_PHONE', 'BANK_ACCOUNT')),
    ADD CONSTRAINT scheduled_transfers_recipient_bank_check CHECK (
        (recipient_type = 'BANK_ACCOUNT') = (recipient_bank_code IS NOT NULL)
    );
