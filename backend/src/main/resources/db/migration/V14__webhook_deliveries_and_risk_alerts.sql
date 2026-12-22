-- V14__webhook_deliveries_and_risk_alerts.sql
-- Payment gateway webhook delivery audit log + transfer risk/velocity alert queue for Admin Backoffice.

CREATE TABLE webhook_deliveries (
    id              UUID         PRIMARY KEY DEFAULT uuidv7(),
    intent_id       UUID         NOT NULL REFERENCES card_topup_intents(id) ON DELETE RESTRICT,
    event_id        VARCHAR(128) NOT NULL,
    event_type      VARCHAR(64)  NOT NULL,
    http_status     INTEGER      NOT NULL,
    delivery_status VARCHAR(20)  NOT NULL CHECK (delivery_status IN ('DELIVERED', 'FAILED')),
    attempt_count   INTEGER      NOT NULL DEFAULT 1,
    error_message   VARCHAR(255),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_webhook_deliveries_created ON webhook_deliveries (created_at DESC, id DESC);

CREATE TABLE risk_alerts (
    id          UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    wallet_id   UUID         NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    transfer_id UUID         REFERENCES transfers(id) ON DELETE RESTRICT,
    rule_code   VARCHAR(40)  NOT NULL,
    severity    VARCHAR(16)  NOT NULL CHECK (severity IN ('MEDIUM', 'HIGH')),
    summary     VARCHAR(255) NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'DISMISSED', 'ACTIONED')),
    resolved_by UUID         REFERENCES users(id) ON DELETE RESTRICT,
    resolved_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_risk_alerts_status_created ON risk_alerts (status, created_at DESC, id DESC);
