-- V5__login_lockout.sql
-- Counts consecutive failed logins; reaching the limit sets locked_until and resets the counter.

ALTER TABLE users
    ADD COLUMN failed_login_count INTEGER     NOT NULL DEFAULT 0,
    ADD COLUMN locked_until       TIMESTAMPTZ NULL,
    ADD CONSTRAINT users_failed_login_count_check CHECK (failed_login_count >= 0);
