-- Which token took over when this one was rotated. A page reload can cancel a refresh after the server rotated the
-- token but before the browser stored the new cookie; following this link for a few seconds keeps that user signed in.
-- NULL for tokens ended by sign-out, a password change or theft detection.
ALTER TABLE identity.refresh_tokens ADD COLUMN replaced_by UUID;
