-- V1__init.sql (PostgreSQL 18)

CREATE TABLE users (
    id            UUID         PRIMARY KEY DEFAULT uuidv7(),
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT users_email_unique UNIQUE (email),
    CONSTRAINT users_email_lowercase_check CHECK (email = LOWER(email)),
    CONSTRAINT users_role_check CHECK (role IN ('USER', 'ADMIN'))
);

CREATE TABLE wallets (
    id         UUID           PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID           NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    balance    NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    currency   CHAR(3)        NOT NULL DEFAULT 'THB',
    status     VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT wallets_user_id_unique UNIQUE (user_id),
    CONSTRAINT wallets_balance_non_negative_check CHECK (balance >= 0),
    CONSTRAINT wallets_currency_check CHECK (currency = 'THB'),
    CONSTRAINT wallets_status_check CHECK (status IN ('ACTIVE', 'FROZEN'))
);

CREATE TABLE refresh_tokens (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT refresh_tokens_token_hash_unique UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_active ON refresh_tokens (expires_at) WHERE revoked_at IS NULL;

CREATE TABLE topups (
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    wallet_id       UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    idempotency_key VARCHAR(128)   NOT NULL,
    request_hash    VARCHAR(64)    NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'COMPLETED',
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT topups_wallet_idempotency_unique UNIQUE (wallet_id, idempotency_key),
    CONSTRAINT topups_amount_positive_check CHECK (amount > 0),
    CONSTRAINT topups_status_check CHECK (status IN ('COMPLETED'))
);

CREATE TABLE transfers (
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    from_wallet_id  UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    to_wallet_id    UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    idempotency_key VARCHAR(128)   NOT NULL,
    request_hash    VARCHAR(64)    NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    note            VARCHAR(255),
    status          VARCHAR(20)    NOT NULL DEFAULT 'COMPLETED',
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT transfers_from_wallet_idempotency_unique UNIQUE (from_wallet_id, idempotency_key),
    CONSTRAINT transfers_amount_positive_check CHECK (amount > 0),
    CONSTRAINT transfers_no_self_transfer_check CHECK (from_wallet_id <> to_wallet_id),
    CONSTRAINT transfers_status_check CHECK (status IN ('COMPLETED'))
);

CREATE INDEX idx_transfers_to_wallet_id ON transfers (to_wallet_id);

CREATE TABLE ledger_entries (
    id                     UUID           PRIMARY KEY DEFAULT uuidv7(),
    wallet_id              UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    counterparty_wallet_id UUID           REFERENCES wallets(id) ON DELETE RESTRICT,
    entry_type             VARCHAR(20)    NOT NULL,
    direction              VARCHAR(10)    NOT NULL,
    amount                 NUMERIC(19, 2) NOT NULL,
    balance_after          NUMERIC(19, 2) NOT NULL,
    reference_type         VARCHAR(20)    NOT NULL,
    reference_id           UUID           NOT NULL,
    created_at             TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT ledger_entries_amount_positive_check CHECK (amount > 0),
    CONSTRAINT ledger_entries_balance_non_negative_check CHECK (balance_after >= 0),
    CONSTRAINT ledger_entries_type_direction_check CHECK (
        (entry_type = 'TOPUP'        AND direction = 'CREDIT' AND reference_type = 'TOPUP') OR
        (entry_type = 'TRANSFER_IN'  AND direction = 'CREDIT' AND reference_type = 'TRANSFER') OR
        (entry_type = 'TRANSFER_OUT' AND direction = 'DEBIT'  AND reference_type = 'TRANSFER')
    )
);

CREATE INDEX idx_ledger_entries_wallet_created
    ON ledger_entries (wallet_id, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_wallet_type_created
    ON ledger_entries (wallet_id, entry_type, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_reference
    ON ledger_entries (reference_type, reference_id);

CREATE TABLE audit_logs (
    id            UUID        PRIMARY KEY DEFAULT uuidv7(),
    actor_user_id UUID        REFERENCES users(id) ON DELETE SET NULL,
    action        VARCHAR(50) NOT NULL,
    entity_type   VARCHAR(50) NOT NULL,
    entity_id     UUID        NOT NULL,
    request_id    VARCHAR(64),
    metadata      JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at DESC);

CREATE TABLE outbox_events (
    id             UUID         PRIMARY KEY DEFAULT uuidv7(),
    aggregate_type VARCHAR(50)  NOT NULL,
    aggregate_id   UUID         NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        JSONB        NOT NULL,
    published_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_events_unpublished
    ON outbox_events (created_at ASC)
    WHERE published_at IS NULL;
