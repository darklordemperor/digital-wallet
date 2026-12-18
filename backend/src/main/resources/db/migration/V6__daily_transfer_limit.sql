-- V6__daily_transfer_limit.sql
-- NULL daily_transfer_limit = use the application default (wallet.transfer.daily-limit).

ALTER TABLE wallets
    ADD COLUMN daily_transfer_limit NUMERIC(19, 2) NULL,
    ADD CONSTRAINT wallets_daily_transfer_limit_positive_check
        CHECK (daily_transfer_limit IS NULL OR daily_transfer_limit > 0);

-- Sum of today's outgoing transfers per sender, evaluated on every transfer.
CREATE INDEX idx_transfers_from_wallet_created ON transfers (from_wallet_id, created_at);
