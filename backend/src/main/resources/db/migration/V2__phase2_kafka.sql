-- V2__phase2_kafka.sql (Phase 2: Kafka consumer deduplication & daily summary)

CREATE TABLE processed_events (
    consumer_group VARCHAR(100) NOT NULL,
    event_id       UUID         NOT NULL,
    processed_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    PRIMARY KEY (consumer_group, event_id)
);

CREATE TABLE daily_wallet_summaries (
    wallet_id      UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    summary_date   DATE           NOT NULL,
    total_in       NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    total_out      NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    transfer_count INTEGER        NOT NULL DEFAULT 0,
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    PRIMARY KEY (wallet_id, summary_date),
    CONSTRAINT daily_wallet_summaries_total_in_non_negative CHECK (total_in >= 0),
    CONSTRAINT daily_wallet_summaries_total_out_non_negative CHECK (total_out >= 0),
    CONSTRAINT daily_wallet_summaries_count_non_negative CHECK (transfer_count >= 0)
);

CREATE INDEX idx_daily_wallet_summaries_wallet_date
    ON daily_wallet_summaries (wallet_id, summary_date DESC);
