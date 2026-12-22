-- V10__totp_mfa.sql
-- TOTP two-factor authentication. The shared secret is stored encrypted (AES-GCM, key from the environment);
-- recovery codes and challenge tokens only as SHA-256 hashes.

CREATE TABLE user_totp (
    user_id           UUID        PRIMARY KEY REFERENCES users(id) ON DELETE RESTRICT,
    secret_ciphertext TEXT        NOT NULL,
    enabled_at        TIMESTAMPTZ,
    -- Highest TOTP time step accepted so far: a code can be used once.
    last_used_step    BIGINT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE totp_recovery_codes (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    code_hash  VARCHAR(64) NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT totp_recovery_codes_unique UNIQUE (user_id, code_hash)
);

CREATE TABLE mfa_challenges (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts   INTEGER     NOT NULL DEFAULT 0,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT mfa_challenges_token_hash_unique UNIQUE (token_hash)
);

CREATE INDEX idx_mfa_challenges_expires ON mfa_challenges (expires_at);
