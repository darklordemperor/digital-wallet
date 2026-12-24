# Separate notification database

**English** · [ภาษาไทย](../../th/concepts/database-per-service.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Schema and migrations

## Why are notifications stored outside the wallet database?

Moving the inbox into a separate application gives it its own migrations and storage. The wallet can commit a payment while the inbox is temporarily unavailable. The cost is that the two databases cannot be restored as one atomic snapshot by the supplied dump scripts.

```mermaid
flowchart TD
    N0["Wallet database"] --> N1["Outbox"] --> N2["Kafka"] --> N3["Notification service"] --> N4["Notification database"]
    N4 --> N5["Inbox and mock mailbox"]
```

## How the wallet implements it

[V1__inbox_and_mailbox.sql · L4–18](../../../notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql#L4-L18)

```sql
CREATE TABLE IF NOT EXISTS notification.notifications (
    id           UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id      UUID         NOT NULL,
    type         VARCHAR(40)  NOT NULL,
    title        VARCHAR(120) NOT NULL,
    body         VARCHAR(255) NOT NULL,
    reference_id UUID,
    read_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT notifications_dedupe_unique UNIQUE NULLS NOT DISTINCT (user_id, type, reference_id)
);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created
    ON notification.notifications (user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notification.notifications (user_id) WHERE read_at IS NULL;
```

The service owns a notifications table and indexes for the time-ordered inbox and unread items. Its user identifier refers to the wallet user by value. There is no cross-database foreign key. The uniqueness constraint treats null reference IDs as equal for this key.

[V23__drop_empty_notification_schema.sql · L6–16](../../../backend/src/main/resources/db/migration/V23__drop_empty_notification_schema.sql#L6-L16)

```sql
DO $$
BEGIN
    IF to_regclass('notification.flyway_schema_history') IS NOT NULL THEN
        RAISE NOTICE 'Schema notification was used by the service: kept, see scripts/move-notification-db.ps1';
        RETURN;
    END IF;
    LOCK TABLE notification.notifications, notification.mock_emails IN ACCESS EXCLUSIVE MODE;
    IF EXISTS (SELECT 1 FROM notification.notifications) OR EXISTS (SELECT 1 FROM notification.mock_emails) THEN
        RAISE NOTICE 'Schema notification has rows: kept, see scripts/move-notification-db.ps1';
        RETURN;
    END IF;
```

V23 checks for evidence of service use and existing rows before removing empty legacy tables. It preserves populated tables for a separate move. A successful migration is therefore insufficient evidence that existing messages have been copied.

## What to check

Read [the upgrade tests](../../../backend/src/test/java/com/example/wallet/DropNotificationSchemaMigrationTest.java#L32-L53) and [the move script](../../../scripts/move-notification-db.ps1). Check the old and new inbox counts before retiring legacy storage. For recovery, verify each database independently.

---

Previous · [PostgreSQL schemas by module](schema-ownership.md) · Next · [Schema compatibility during upgrades](migration-compatibility.md)
