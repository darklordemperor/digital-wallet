-- A passkey is a key pair. The private key never leaves the user's device (or their password manager), so this table
-- holds nothing that opens an account: unlike password hashes, there is nothing to guess.
CREATE TABLE identity.passkeys (
    id            UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id       UUID         NOT NULL REFERENCES identity.users (id) ON DELETE CASCADE,
    -- Chosen by the device, up to 1023 bytes. The browser sends it with every sign-in.
    credential_id BYTEA        NOT NULL,
    -- "Attested credential data" of the WebAuthn standard: the credential id once more and the public key.
    public_key    BYTEA        NOT NULL,
    -- Counts up with every use on hardware keys, which shows a copied key. Stays 0 on passkeys that are synchronized.
    sign_count    BIGINT       NOT NULL,
    -- Synchronized between the devices of the user. False: lost together with the device.
    backed_up     BOOLEAN      NOT NULL,
    name          VARCHAR(80)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_used_at  TIMESTAMPTZ,
    CONSTRAINT passkeys_credential_id_unique UNIQUE (credential_id)
);

CREATE INDEX idx_passkeys_user ON identity.passkeys (user_id);

-- Random numbers that a device has to sign. Each works once, so a recorded answer is worth nothing.
CREATE TABLE identity.passkey_challenges (
    challenge  BYTEA       PRIMARY KEY,
    -- The signed-in user who adds a passkey. NULL: a sign-in, where nobody is known yet.
    user_id    UUID        REFERENCES identity.users (id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_passkey_challenges_expires_at ON identity.passkey_challenges (expires_at);
