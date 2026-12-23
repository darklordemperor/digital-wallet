-- V23__drop_empty_notification_schema.sql
-- The notification service has its own database now. On a new database V8, V11 and V20 still make its two tables here;
-- they are empty and go away. With rows in them, or when the service has used them (it leaves its Flyway history), they
-- stay: scripts/move-notification-db.ps1 copies the rows and then drops the schema.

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
    DROP TABLE notification.notifications, notification.mock_emails;
    -- Without CASCADE: fails rather than dropping something nobody expected there.
    DROP SCHEMA notification;
END
$$;
