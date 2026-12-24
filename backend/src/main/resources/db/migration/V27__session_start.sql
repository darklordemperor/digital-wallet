-- When the user signed in. Every renewal copies it to the next refresh token, so a session can end after a fixed time
-- even if it is used all the time. Sessions that exist now count from here. The default also serves the previous
-- version during a rolling update.
ALTER TABLE identity.refresh_tokens ADD COLUMN session_started_at TIMESTAMPTZ NOT NULL DEFAULT now();
