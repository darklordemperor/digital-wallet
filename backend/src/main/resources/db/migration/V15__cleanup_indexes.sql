-- V15__cleanup_indexes.sql
-- Support the nightly ExpiredDataCleanupJob range deletes (mfa_challenges already has idx_mfa_challenges_expires).

CREATE INDEX idx_transfer_otp_expires ON transfer_otp_challenges (expires_at);

CREATE INDEX idx_mock_emails_created ON mock_emails (created_at);
