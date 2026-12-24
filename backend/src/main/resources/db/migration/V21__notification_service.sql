-- V21__notification_service.sql
-- The tables in schema "notification" now belong to the notification service, which has its own Flyway history. A
-- foreign key across services would tie its tables to this database, so the two that point at users go away.

ALTER TABLE notification.notifications DROP CONSTRAINT notifications_user_id_fkey;
ALTER TABLE notification.mock_emails DROP CONSTRAINT mock_emails_user_id_fkey;
