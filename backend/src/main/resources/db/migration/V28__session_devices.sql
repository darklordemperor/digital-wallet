-- One session is one sign-in on one device. Every renewal copies session_id, last_active_at and user_agent to the next
-- refresh token, so the list of devices is the list of valid tokens. The defaults also serve the previous version
-- during a rolling update: a session it renews appears as an unknown device until the next sign-in.
-- The random default rewrites the table; it is small.
ALTER TABLE identity.refresh_tokens
    ADD COLUMN session_id UUID NOT NULL DEFAULT gen_random_uuid(),
    ADD COLUMN last_active_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN user_agent VARCHAR(255);

-- Read by every request with an access token.
CREATE INDEX idx_refresh_tokens_session ON identity.refresh_tokens (session_id) WHERE revoked_at IS NULL;
