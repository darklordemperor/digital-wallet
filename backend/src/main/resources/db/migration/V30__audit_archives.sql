-- Months of the audit log that were moved to object storage. Their partition is gone, so this is also what lets the
-- verification of the hash chain step over the missing positions.
--
-- ranges: the positions of the month as [{"first":1,"last":998,"hash":"..."}], where hash is the one of the last row.
-- Usually one range. Rows written around midnight at the end of a month can be sealed in another order, which gives
-- more. seal: HMAC over the whole row. Without it, somebody with access to the database could delete audit rows and
-- explain the gap with a row here.
CREATE TABLE audit.audit_archives (
    month       DATE         PRIMARY KEY,
    object_key  VARCHAR(200) NOT NULL,
    sha256      VARCHAR(64)  NOT NULL,
    row_count   BIGINT       NOT NULL CHECK (row_count > 0),
    size_bytes  BIGINT       NOT NULL,
    ranges      JSONB        NOT NULL,
    seal        BYTEA        NOT NULL,
    archived_at TIMESTAMPTZ  NOT NULL
);
