-- V13__card_topup_webhooks.sql
-- Mock credit card top-up intents (3DS OTP + signed webhook confirmation) and masked saved cards.
-- Raw PAN and CVV are never stored.

CREATE TABLE saved_cards (
    id          UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    card_token  VARCHAR(64)  NOT NULL UNIQUE,
    brand       VARCHAR(20)  NOT NULL,
    last4       CHAR(4)      NOT NULL,
    exp_month   SMALLINT     NOT NULL CHECK (exp_month BETWEEN 1 AND 12),
    exp_year    SMALLINT     NOT NULL CHECK (exp_year >= 2024),
    holder_name VARCHAR(120) NOT NULL,
    nickname    VARCHAR(60),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT saved_cards_user_card_unique UNIQUE (user_id, brand, last4, exp_month, exp_year)
);

CREATE INDEX idx_saved_cards_user ON saved_cards (user_id, created_at DESC);

CREATE TABLE card_topup_intents (
    id                UUID           PRIMARY KEY DEFAULT uuidv7(),
    wallet_id         UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    user_id           UUID           NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    idempotency_key   VARCHAR(128)   NOT NULL,
    request_hash      VARCHAR(64)    NOT NULL,
    amount            NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    card_brand        VARCHAR(20)    NOT NULL,
    card_last4        CHAR(4)        NOT NULL,
    exp_month         SMALLINT       NOT NULL,
    exp_year          SMALLINT       NOT NULL,
    holder_name       VARCHAR(120)   NOT NULL,
    save_card         BOOLEAN        NOT NULL DEFAULT FALSE,
    card_nickname     VARCHAR(60),
    otp_hash          VARCHAR(64)    NOT NULL,
    otp_ref           VARCHAR(8)     NOT NULL,
    otp_attempts      INTEGER        NOT NULL DEFAULT 0,
    expires_at        TIMESTAMPTZ    NOT NULL,
    status            VARCHAR(20)    NOT NULL DEFAULT 'PENDING_3DS'
        CHECK (status IN ('PENDING_3DS', 'SUCCEEDED', 'FAILED', 'EXPIRED')),
    provider_event_id VARCHAR(128)   UNIQUE,
    failure_reason    VARCHAR(255),
    topup_id          UUID           REFERENCES topups(id) ON DELETE RESTRICT,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT card_topup_intents_wallet_idempotency_unique UNIQUE (wallet_id, idempotency_key)
);

CREATE INDEX idx_card_topup_intents_user_created ON card_topup_intents (user_id, created_at DESC);
