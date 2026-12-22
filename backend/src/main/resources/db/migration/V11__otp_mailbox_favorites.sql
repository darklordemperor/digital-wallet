-- V11__otp_mailbox_favorites.sql
-- Per-transfer one-time codes sent by (mock) email, the mock mailbox, and favorite transfers.

CREATE TABLE transfer_otp_challenges (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    -- SHA-256 of challenge id + code; the code itself is only in the email.
    code_hash   VARCHAR(64) NOT NULL,
    -- The code only approves the recipient and amount it was requested for.
    fingerprint VARCHAR(64) NOT NULL,
    reference   VARCHAR(8)  NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    attempts    INTEGER     NOT NULL DEFAULT 0,
    consumed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_transfer_otp_user_created ON transfer_otp_challenges (user_id, created_at DESC);

-- Simulated outgoing email. Nothing is sent; the app shows these in its Mailbox page.
CREATE TABLE mock_emails (
    id         UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    to_email   VARCHAR(255) NOT NULL,
    subject    VARCHAR(200) NOT NULL,
    body       TEXT         NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_mock_emails_user_created ON mock_emails (user_id, created_at DESC, id DESC);

CREATE TABLE favorite_transfers (
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    owner_user_id   UUID           NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    recipient_type  VARCHAR(20)    NOT NULL,
    bank_code       CHAR(3),
    recipient_value VARCHAR(255)   NOT NULL,
    recipient_name  VARCHAR(120)   NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    note            VARCHAR(255),
    nickname        VARCHAR(60)    NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT favorite_transfers_type_check CHECK (recipient_type IN ('PROMPTPAY_PHONE', 'BANK_ACCOUNT', 'EMAIL')),
    CONSTRAINT favorite_transfers_bank_check CHECK ((recipient_type = 'BANK_ACCOUNT') = (bank_code IS NOT NULL)),
    CONSTRAINT favorite_transfers_amount_positive_check CHECK (amount > 0)
);

CREATE INDEX idx_favorite_transfers_owner ON favorite_transfers (owner_user_id, created_at DESC);

-- How the sender addressed the recipient, for the receipt icon (NULL on transfers made before V11).
ALTER TABLE transfers
    ADD COLUMN recipient_type      VARCHAR(20),
    ADD COLUMN recipient_bank_code CHAR(3),
    -- The phone / account / email the sender typed, so "add to favorites" can repeat the transfer.
    -- Only ever returned to the sender.
    ADD COLUMN recipient_value     VARCHAR(255);
