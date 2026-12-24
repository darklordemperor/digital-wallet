# ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน

[English](../../en/concepts/database-per-service.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · โครงสร้างฐานข้อมูลและการย้ายข้อมูล

## ทำไมบริการแจ้งเตือนจึงเก็บข้อมูลแยกจากฐานข้อมูลกระเป๋าเงิน?

การย้ายกล่องจดหมายไปยังแอปแยกให้มันมี migration และที่เก็บของตัวเอง กระเป๋าสามารถ commit การชำระเงินขณะที่กล่องจดหมายไม่พร้อมชั่วคราว ค่าใช้จ่ายคือฐานข้อมูลสองฐานไม่สามารถกู้คืนเป็นภาพนิ่งอะตอมเดียวโดยสคริปต์ dump ที่ให้มา

```mermaid
flowchart TD
    N0["ฐานข้อมูลกระเป๋าเงิน"] --> N1["Outbox"] --> N2["Kafka"] --> N3["บริการแจ้งเตือน"] --> N4["ฐานข้อมูลการแจ้งเตือน"]
    N4 --> N5["กล่องจดหมายและกล่องจดหมายจำลอง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

บริการเป็นเจ้าของตารางแจ้งเตือนและดัชนีสำหรับกล่องจดหมายที่เรียงตามเวลาและรายการที่ยังไม่อ่าน ตัวระบุผู้ใช้ของบริการอ้างอิงถึงผู้ใช้กระเป๋าเงินโดยค่า (by value) ไม่มีคีย์ต่างประเทศข้ามฐานข้อมูล ข้อจำกัดความซ้ำกันถือว่า ID การอ้างอิงที่เป็น null เท่ากันสำหรับคีย์นี้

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

V23 ตรวจสอบหลักฐานการใช้งานบริการและแถวที่มีอยู่ก่อนจะลบตารางเก่าที่ว่างเปล่า โดยยังคงรักษาตารางที่มีข้อมูลไว้สำหรับการย้ายแยกต่างหาก ดังนั้นการย้ายที่สำเร็จจึงไม่ใช่หลักฐานเพียงพอว่าข้อความที่มีอยู่ได้ถูกคัดลอกแล้ว

## วิธีตรวจสอบ

อ่าน [การทดสอบการอัปเกรด](../../../backend/src/test/java/com/example/wallet/DropNotificationSchemaMigrationTest.java#L32-L53) และ [สคริปต์ย้าย](../../../scripts/move-notification-db.ps1) ตรวจสอบจำนวนกล่องจดหมายเก่าและใหม่ก่อนจะเลิกใช้พื้นที่จัดเก็บเก่า สำหรับการกู้คืน ให้ตรวจสอบแต่ละฐานข้อมูลแยกกัน

---

ก่อนหน้า · [การแยก PostgreSQL Schema ตามโมดูล](schema-ownership.md) · ถัดไป · [ความเข้ากันได้ของ Schema ระหว่างอัปเกรด](migration-compatibility.md)
