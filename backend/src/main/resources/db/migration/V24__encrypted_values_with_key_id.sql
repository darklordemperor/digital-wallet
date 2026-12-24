-- V24__encrypted_values_with_key_id.sql
-- Encrypted values now name their key: v2:<key id>:<data>. Older ones (v1:<data>) stay valid until the key is replaced.
-- Plain text is still refused.

ALTER TABLE recipient.payment_aliases
    DROP CONSTRAINT payment_aliases_encrypted_check,
    ADD CONSTRAINT payment_aliases_encrypted_check CHECK (alias_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE recipient.saved_recipients
    DROP CONSTRAINT saved_recipients_encrypted_check,
    ADD CONSTRAINT saved_recipients_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE transfer.favorite_transfers
    DROP CONSTRAINT favorite_transfers_encrypted_check,
    ADD CONSTRAINT favorite_transfers_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE transfer.transfers
    DROP CONSTRAINT transfers_encrypted_check,
    ADD CONSTRAINT transfers_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE scheduling.scheduled_transfers
    DROP CONSTRAINT scheduled_transfers_encrypted_check,
    ADD CONSTRAINT scheduled_transfers_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
