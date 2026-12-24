# ดัชนีเฉพาะส่วนสำหรับงานที่รอดำเนินการ

[English](../../en/concepts/partial-indexes.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ทำไมจึงสร้างดัชนีเฉพาะเหตุการณ์ที่ยังไม่ได้ส่ง?

Outbox อาจมีเหตุการณ์ที่เผยแพร่หลายรายการและรายการที่ยังไม่เสร็จเพียงเล็กน้อย ผู้เผยแพร่จะถามซ้ำๆ เกี่ยวกับงานที่ยังไม่เสร็จที่เก่าที่สุด PostgreSQL สามารถรักษาดัชนีขนาดเล็กกว่าที่มีเฉพาะแถวที่สอดคล้องกับเงื่อนไขนั้น

```mermaid
flowchart TD
    N0["เหตุการณ์ใหม่โดยไม่มีเวลาเผยแพร่"] --> N1["ดัชนีรอ"] --> N2["อ่านชุดที่เก่าที่สุด"] --> N3["การยืนยัน Kafka"] --> N4["ตั้งเวลาเผยแพร่"] --> N5["ทิ้งดัชนีรอ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[V1__init.sql · L125–127](../../../backend/src/main/resources/db/migration/V1__init.sql#L125-L127)

```sql
CREATE INDEX idx_outbox_events_unpublished
    ON outbox_events (created_at ASC)
    WHERE published_at IS NULL;
```

เงื่อนไขของ index เลือกเฉพาะแถวที่ยังไม่เผยแพร่ เมื่ออัปเดตเวลาเผยแพร่ แถวนั้นจะออกจาก index แต่ยังอยู่ในตารางจนกว่างานล้างข้อมูลจะลบออก

[JdbcOutboxEventRepository.java · L82–93](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L82-L93)

```java
public List<OutboxEvent> claimUnpublishedBatch(int limit) {
    return jdbcClient
            .sql("""
                    SELECT id, aggregate_type, aggregate_id, event_type, payload::text,
                           published_at, created_at, trace_parent
                    FROM shared.outbox_events
                    WHERE published_at IS NULL
                    ORDER BY created_at ASC
                    LIMIT :limit
                    FOR UPDATE SKIP LOCKED
                    """)
            .param("limit", limit)
```

ฐานข้อมูลทำซ้ำคำทำนาย, ขอเวลาสร้างแบบเรียงลำดับ และจำกัดขนาดชุด การล็อกข้ามแถวที่ธุรกรรมอื่นถือไว้ มีวัตถุประสงค์ต่างจากดัชนีซึ่งช่วยค้นหางาน

## วิธีตรวจสอบ

เปรียบเทียบ [ดัชนีตารางเวลาแบบแอคทีฟ](../../../backend/src/main/resources/db/migration/V4__scheduled_transfers.sql#L28-L29) กับ [ดัชนีกล่องรับจดหมายที่ยังไม่อ่าน](../../../notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql#L15-L18) แต่ละตัวรองรับส่วนย่อยหนึ่งชุด รายงานประวัติทั้งหมดต้องการเส้นทางเข้าถึงที่ต่างกัน

---

ก่อนหน้า · [ดัชนีหลายคอลัมน์สำหรับประวัติธุรกรรม](indexing.md) · ถัดไป · [JdbcClient และการผูกพารามิเตอร์ SQL](jdbc.md)
