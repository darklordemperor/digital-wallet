# JSONB และข้อมูลกำกับเหตุการณ์

[English](../../en/concepts/jsonb.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ทำไม Outbox จึงจัดเก็บทั้ง JSON และคอลัมน์ปกติ?

ข้อความต่างกันต้องการฟิลด์ต่างกัน การโอนที่เสร็จสิ้นและคำขออีเมลสามารถแบ่งปันคิวการเผยแพร่เดียวกันโดยไม่ต้องแบ่งปันเนื้อหาเดียวกัน ผู้เผยแพร่ยังคงต้องการวิธีที่สอดคล้องกันในการระบุ เรียงลำดับ และทำเครื่องหมายเหตุการณ์แต่ละรายการ

```mermaid
flowchart TD
    N0["ข้อมูลเหตุการณ์แบบกำหนดประเภท"] --> N1["โหลด JSON"] --> N2["แถวกล่องออก"]
    N3["Event ID and timestamps"] --> N2
    N2 --> N4["อ่านโหลดข้อมูลเป็นข้อความ"] --> N5["บันทึก Kafka"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[V1__init.sql · L115–123](../../../backend/src/main/resources/db/migration/V1__init.sql#L115-L123)

```sql
CREATE TABLE outbox_events (
    id             UUID         PRIMARY KEY DEFAULT uuidv7(),
    aggregate_type VARCHAR(50)  NOT NULL,
    aggregate_id   UUID         NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        JSONB        NOT NULL,
    published_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
```

ตารางเริ่มต้นเก็บประเภทเหตุการณ์ ตัวระบุรวม และเวลาเป็นคอลัมน์ที่มีชื่อ โหลด JSONB มีข้อมูลเฉพาะเหตุการณ์ การสอบถามงานค้างสามารถกรองตามเวลาการเผยแพร่โดยไม่ต้องตรวจสอบเนื้อหาข้อความแต่ละรายการ

[JdbcOutboxEventRepository.java · L48–65](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L48-L65)

```java
OutboxEvent event = jdbcClient
        .sql("""
                INSERT INTO shared.outbox_events
                    (aggregate_type, aggregate_id, event_type, payload, trace_parent, published_at)
                VALUES (:aggregateType, :aggregateId, :eventType, CAST(:payload AS jsonb), :traceParent,
                        CASE WHEN :sent THEN NOW() END)
                RETURNING id, aggregate_type, aggregate_id, event_type, payload::text,
                          published_at, created_at, trace_parent
                """)
        .param("aggregateType", aggregateType)
        .param("aggregateId", aggregateId)
        .param("eventType", eventType)
        .param("payload", payloadJson)
        .param("traceParent", traceContextCodec.currentTraceParent())
        // Debezium reads the insert from PostgreSQL's log. For this application the work is done then.
        .param("sent", sentFromTheLog)
        .query(this::mapOutboxEvent)
        .single();
```

ตัวเชื่อมต่อ JDBC จะผูกโหลดที่อนุกรมวิธานและแปลงเป็น JSONB RETURNING จัดหาตัวระบุและเวลาที่ถูกสร้างขึ้นในคำสั่งเดียวกัน ตัวเชื่อมต่ออ่าน JSON ของฐานข้อมูลเป็นข้อความสำหรับโมเดลเหตุการณ์ พารามิเตอร์ `sent` ตั้งเวลาการเผยแพร่ระหว่างการแทรกในโหมดตามบันทึก ในโหมดแอปพลิเคชันเริ่มต้นเวลาจะยังคงเป็น null จนกว่าจะมีการเผยแพร่

## วิธีตรวจสอบ

เอกสาร JSON ที่ถูกต้องยังคงมีฟิลด์ธุรกิจที่ผิด อ่าน [การทดสอบสัญญาเหตุการณ์ Kafka](event-contracts.md) เพื่อดูว่าฟิลด์ที่จำเป็นและการแทนค่าเงินถูกตรวจสอบที่ไหน

---

ก่อนหน้า · [JdbcClient และการผูกพารามิเตอร์ SQL](jdbc.md) · ถัดไป · [การใช้ UPSERT กับยอดสรุปรายวัน](upserts.md)
