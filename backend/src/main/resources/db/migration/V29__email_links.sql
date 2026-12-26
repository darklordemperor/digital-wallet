-- Links that work once, sent by email: a new password for a forgotten one, and the proof that an address is the user's.
-- Only the hash is stored, so a copy of this table opens nothing.
CREATE TABLE identity.email_links (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID        NOT NULL REFERENCES identity.users (id) ON DELETE CASCADE,
    purpose    VARCHAR(20) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT email_links_token_hash_unique UNIQUE (token_hash),
    CONSTRAINT email_links_purpose_check CHECK (purpose IN ('RESET_PASSWORD', 'VERIFY_EMAIL'))
);

CREATE INDEX idx_email_links_user ON identity.email_links (user_id, purpose, created_at DESC);
CREATE INDEX idx_email_links_expires_at ON identity.email_links (expires_at);

-- NULL: nobody has shown yet that the address is theirs. That is true for all accounts that exist now.
ALTER TABLE identity.users ADD COLUMN email_verified_at TIMESTAMPTZ;
