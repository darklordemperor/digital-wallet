-- ClickHouse OLAP analytics schema for Digital Wallet.
-- Consumes Kafka events directly (no PII: emails and names are intentionally excluded).

CREATE DATABASE IF NOT EXISTS wallet_analytics;

-- 1. Completed transfers: Kafka stream -> ReplacingMergeTree (deduplicates at-least-once retries by transfer_id).
CREATE TABLE IF NOT EXISTS wallet_analytics.transfer_completed_kafka
(
    transferId   UUID,
    fromWalletId UUID,
    toWalletId   UUID,
    amount       String,
    currency     String,
    occurredAt   String
)
ENGINE = Kafka
SETTINGS
    kafka_broker_list = 'kafka:29092',
    kafka_topic_list = 'wallet.transfer.completed',
    kafka_group_name = 'wallet-clickhouse-transfers-group',
    kafka_format = 'JSONEachRow',
    kafka_num_consumers = 1,
    kafka_skip_broken_messages = 100;

CREATE TABLE IF NOT EXISTS wallet_analytics.transfer_events
(
    transfer_id    UUID,
    from_wallet_id UUID,
    to_wallet_id   UUID,
    amount         Decimal(19, 2),
    currency       LowCardinality(String),
    occurred_at    DateTime64(3, 'UTC'),
    ingested_at    DateTime64(3, 'UTC') DEFAULT now64(3)
)
ENGINE = ReplacingMergeTree(ingested_at)
PARTITION BY toYYYYMM(occurred_at)
ORDER BY (occurred_at, transfer_id);

CREATE MATERIALIZED VIEW IF NOT EXISTS wallet_analytics.transfer_completed_mv
TO wallet_analytics.transfer_events AS
SELECT
    transferId AS transfer_id,
    fromWalletId AS from_wallet_id,
    toWalletId AS to_wallet_id,
    toDecimal128(amount, 2) AS amount,
    currency,
    parseDateTime64BestEffort(occurredAt, 3, 'UTC') AS occurred_at
FROM wallet_analytics.transfer_completed_kafka;

-- 2. Reversed transfers: Kafka stream -> ReplacingMergeTree.
CREATE TABLE IF NOT EXISTS wallet_analytics.transfer_reversed_kafka
(
    reversalId         UUID,
    transferId         UUID,
    fromWalletId       UUID,
    toWalletId         UUID,
    amount             String,
    originalTransferAt String
)
ENGINE = Kafka
SETTINGS
    kafka_broker_list = 'kafka:29092',
    kafka_topic_list = 'wallet.transfer.reversed',
    kafka_group_name = 'wallet-clickhouse-reversals-group',
    kafka_format = 'JSONEachRow',
    kafka_num_consumers = 1,
    kafka_skip_broken_messages = 100;

CREATE TABLE IF NOT EXISTS wallet_analytics.transfer_reversals
(
    reversal_id          UUID,
    transfer_id          UUID,
    from_wallet_id       UUID,
    to_wallet_id         UUID,
    amount               Decimal(19, 2),
    original_transfer_at DateTime64(3, 'UTC'),
    ingested_at          DateTime64(3, 'UTC') DEFAULT now64(3)
)
ENGINE = ReplacingMergeTree(ingested_at)
PARTITION BY toYYYYMM(original_transfer_at)
ORDER BY (original_transfer_at, reversal_id);

CREATE MATERIALIZED VIEW IF NOT EXISTS wallet_analytics.transfer_reversed_mv
TO wallet_analytics.transfer_reversals AS
SELECT
    reversalId AS reversal_id,
    transferId AS transfer_id,
    fromWalletId AS from_wallet_id,
    toWalletId AS to_wallet_id,
    toDecimal128(amount, 2) AS amount,
    parseDateTime64BestEffort(originalTransferAt, 3, 'UTC') AS original_transfer_at
FROM wallet_analytics.transfer_reversed_kafka;

-- 3. Volume and count per hour. A plain view: a summing table filled by a materialized view would count an event twice
-- when Kafka delivers it twice, because the duplicates are only removed from transfer_events later. FINAL ignores them.
CREATE VIEW IF NOT EXISTS wallet_analytics.hourly_transfer_metrics AS
SELECT
    toStartOfHour(occurred_at) AS hour,
    currency,
    count() AS transfer_count,
    sum(amount) AS total_amount
FROM wallet_analytics.transfer_events FINAL
GROUP BY hour, currency;
