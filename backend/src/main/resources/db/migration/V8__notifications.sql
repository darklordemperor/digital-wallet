-- V8__notifications.sql
-- Persistent in-app inbox. SSE only reaches users who are online; this table keeps what they missed.

CREATE TABLE notifications (
    id           UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id      UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    type         VARCHAR(40)  NOT NULL,
    title        VARCHAR(120) NOT NULL,
    body         VARCHAR(255) NOT NULL,
    reference_id UUID,
    read_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    -- At-least-once Kafka delivery: the same event must not create a second notification.
    CONSTRAINT notifications_dedupe_unique UNIQUE NULLS NOT DISTINCT (user_id, type, reference_id)
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC, id DESC);
CREATE INDEX idx_notifications_user_unread ON notifications (user_id) WHERE read_at IS NULL;
