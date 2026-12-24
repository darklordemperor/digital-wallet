-- The two tables that grow forever and are never cleaned up are split by month (UTC). A query for one month reads one
-- small partition and its small indexes, and an old month can be moved to cheaper storage or detached as a whole.
--
-- The price: a unique constraint on a partitioned table must contain created_at. So PostgreSQL no longer guarantees
-- that an id, or a position in the audit chain, is unique across months. Ids are random enough (uuidv7), and the
-- verification of the chain now also counts its rows.
--
-- This copies both tables while they are locked. That is fine for a small database. A big one needs another way: attach
-- the old table as one partition, after a CHECK constraint was added NOT VALID and validated.
SET LOCAL statement_timeout = 0;

-- Creates the missing partitions of a table for the months of the two dates and all months between them. Returns how
-- many. The new table is attached afterwards, because CREATE TABLE ... PARTITION OF would block reads of the parent.
CREATE FUNCTION shared.add_month_partitions(parent regclass, first_month date, last_month date) RETURNS integer
    LANGUAGE plpgsql AS $$
DECLARE
    parent_schema text;
    parent_name   text;
    month         date := date_trunc('month', first_month);
    part          text;
    created       integer := 0;
BEGIN
    SELECT n.nspname, c.relname INTO parent_schema, parent_name
    FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE c.oid = parent;
    -- Several instances run this at the same time.
    PERFORM pg_advisory_xact_lock(hashtext('month partitions of ' || parent_schema || '.' || parent_name));
    WHILE month <= last_month LOOP
        part := parent_name || to_char(month, '_YYYY_MM');
        IF to_regclass(format('%I.%I', parent_schema, part)) IS NULL THEN
            EXECUTE format('CREATE TABLE %I.%I (LIKE %s INCLUDING ALL)', parent_schema, part, parent);
            EXECUTE format('ALTER TABLE %s ATTACH PARTITION %I.%I FOR VALUES FROM (%L) TO (%L)',
                parent, parent_schema, part,
                month::timestamp AT TIME ZONE 'UTC', (month + interval '1 month')::timestamp AT TIME ZONE 'UTC');
            created := created + 1;
        END IF;
        month := month + interval '1 month';
    END LOOP;
    RETURN created;
END;
$$;

ALTER TABLE ledger.ledger_entries RENAME TO ledger_entries_before_v25;
CREATE TABLE ledger.ledger_entries (LIKE ledger.ledger_entries_before_v25 INCLUDING DEFAULTS INCLUDING CONSTRAINTS)
    PARTITION BY RANGE (created_at);

ALTER TABLE audit.audit_logs RENAME TO audit_logs_before_v25;
CREATE TABLE audit.audit_logs (LIKE audit.audit_logs_before_v25 INCLUDING DEFAULTS INCLUDING CONSTRAINTS)
    PARTITION BY RANGE (created_at);

DO $$
DECLARE
    t       text;
    oldest  date;
    copied  bigint;
    present bigint;
BEGIN
    FOREACH t IN ARRAY ARRAY['ledger.ledger_entries', 'audit.audit_logs'] LOOP
        EXECUTE format('SELECT coalesce(min(created_at), now()) AT TIME ZONE ''UTC'' FROM %s_before_v25', t) INTO oldest;
        -- Rows outside of all months are kept too. There should be none: see the alert PartitionMissing.
        EXECUTE format('CREATE TABLE %s_default PARTITION OF %s DEFAULT', t, t);
        -- A few months back as well, for the demo data.
        PERFORM shared.add_month_partitions(
            t::regclass, least(oldest, (now() - interval '3 months')::date), (now() + interval '3 months')::date);
        EXECUTE format('INSERT INTO %s SELECT * FROM %s_before_v25', t, t);
        GET DIAGNOSTICS copied = ROW_COUNT;
        EXECUTE format('SELECT count(*) FROM %s_before_v25', t) INTO present;
        IF copied <> present THEN
            RAISE EXCEPTION '% of % rows copied to %', copied, present, t;
        END IF;
    END LOOP;
END;
$$;

DROP TABLE ledger.ledger_entries_before_v25;
DROP TABLE audit.audit_logs_before_v25;

-- The same constraints and indexes as before, except for created_at in the unique ones.
ALTER TABLE ledger.ledger_entries
    ADD CONSTRAINT ledger_entries_pkey PRIMARY KEY (id, created_at),
    ADD CONSTRAINT ledger_entries_wallet_id_fkey
        FOREIGN KEY (wallet_id) REFERENCES ledger.wallets (id) ON DELETE RESTRICT,
    ADD CONSTRAINT ledger_entries_counterparty_wallet_id_fkey
        FOREIGN KEY (counterparty_wallet_id) REFERENCES ledger.wallets (id) ON DELETE RESTRICT;
CREATE INDEX idx_ledger_entries_wallet_created ON ledger.ledger_entries (wallet_id, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_wallet_type_created
    ON ledger.ledger_entries (wallet_id, entry_type, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_reference ON ledger.ledger_entries (reference_type, reference_id);

ALTER TABLE audit.audit_logs
    ADD CONSTRAINT audit_logs_pkey PRIMARY KEY (id, created_at),
    ADD CONSTRAINT uq_audit_logs_chain_seq UNIQUE (chain_seq, created_at),
    ADD CONSTRAINT audit_logs_actor_user_id_fkey
        FOREIGN KEY (actor_user_id) REFERENCES identity.users (id) ON DELETE SET NULL;
CREATE INDEX idx_audit_logs_entity ON audit.audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_created_at ON audit.audit_logs (created_at DESC);
CREATE INDEX idx_audit_logs_action_created_at ON audit.audit_logs (action, created_at DESC);
CREATE INDEX idx_audit_logs_entity_id_created_at ON audit.audit_logs (entity_id, created_at DESC);
CREATE INDEX idx_audit_logs_unsealed ON audit.audit_logs (created_at, id) WHERE chain_seq IS NULL;

CREATE TRIGGER trg_audit_logs_guard
    BEFORE UPDATE OR DELETE ON audit.audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit.audit_logs_guard();
