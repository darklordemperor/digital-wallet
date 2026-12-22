-- Tamper-evident audit log: a background sealer links every audit row into an HMAC-SHA256 hash chain.
-- chain_seq = position in the chain (seal order), prev_hash = row_hash of chain_seq - 1, row_hash =
-- HMAC(key, prev_hash || canonical row). Editing a sealed row breaks its hash; deleting one leaves a gap.
-- Sealing is asynchronous so money moves never serialize on a single "chain head" row lock.
ALTER TABLE audit_logs
    ADD COLUMN chain_seq BIGINT,
    ADD COLUMN prev_hash BYTEA,
    ADD COLUMN row_hash  BYTEA;

ALTER TABLE audit_logs ADD CONSTRAINT uq_audit_logs_chain_seq UNIQUE (chain_seq);
ALTER TABLE audit_logs ADD CONSTRAINT ck_audit_logs_chain_complete CHECK (
    (chain_seq IS NULL AND prev_hash IS NULL AND row_hash IS NULL)
    OR (chain_seq IS NOT NULL AND row_hash IS NOT NULL AND (chain_seq = 1 OR prev_hash IS NOT NULL))
);

-- The sealer reads unsealed rows oldest first.
CREATE INDEX idx_audit_logs_unsealed ON audit_logs (created_at, id) WHERE chain_seq IS NULL;

-- Defence in depth (the chain is the real control): the application role cannot change or delete a sealed
-- row, and sealing may only fill in the three chain columns once.
CREATE FUNCTION audit_logs_guard() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.chain_seq IS NOT NULL THEN
            RAISE EXCEPTION 'sealed audit log rows cannot be deleted' USING ERRCODE = 'insufficient_privilege';
        END IF;
        RETURN OLD;
    END IF;
    IF OLD.chain_seq IS NOT NULL
        OR NEW.id IS DISTINCT FROM OLD.id
        OR NEW.actor_user_id IS DISTINCT FROM OLD.actor_user_id
        OR NEW.action IS DISTINCT FROM OLD.action
        OR NEW.entity_type IS DISTINCT FROM OLD.entity_type
        OR NEW.entity_id IS DISTINCT FROM OLD.entity_id
        OR NEW.request_id IS DISTINCT FROM OLD.request_id
        OR NEW.metadata IS DISTINCT FROM OLD.metadata
        OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'audit log rows are append-only' USING ERRCODE = 'insufficient_privilege';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_audit_logs_guard
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit_logs_guard();
