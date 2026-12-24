-- The wallet backend created these two tables (its V8 and V11) and moved them into this schema (V20). They belong to
-- this service now. IF NOT EXISTS adopts them with their rows, and creates them when the service has its own database.

CREATE TABLE IF NOT EXISTS notification.notifications (
    id           UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id      UUID         NOT NULL,
    type         VARCHAR(40)  NOT NULL,
    title        VARCHAR(120) NOT NULL,
    body         VARCHAR(255) NOT NULL,
    reference_id UUID,
    read_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT notifications_dedupe_unique UNIQUE NULLS NOT DISTINCT (user_id, type, reference_id)
);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created
    ON notification.notifications (user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notification.notifications (user_id) WHERE read_at IS NULL;

-- Simulated outgoing email. Nothing is sent; the app shows these in its Mailbox page.
CREATE TABLE IF NOT EXISTS notification.mock_emails (
    id         UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID         NOT NULL,
    to_email   VARCHAR(255) NOT NULL,
    subject    VARCHAR(200) NOT NULL,
    body       TEXT         NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_mock_emails_user_created
    ON notification.mock_emails (user_id, created_at DESC, id DESC);

-- Kafka delivers at least once: the id of every handled event, written in the same transaction as its effect.
CREATE TABLE notification.processed_events (
    consumer_group VARCHAR(100) NOT NULL,
    event_id       UUID         NOT NULL,
    processed_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    PRIMARY KEY (consumer_group, event_id)
);
