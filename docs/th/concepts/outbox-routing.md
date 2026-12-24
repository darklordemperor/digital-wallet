# เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox

[English](../../en/concepts/outbox-routing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การเผยแพร่และจับการเปลี่ยนแปลงข้อมูล

## Backend สองเวอร์ชันเลือกผู้ส่งเหตุการณ์ต่างกันได้อย่างไร?

ระหว่างอัปเดตระบบ process หนึ่งอาจใช้โหมด app ขณะที่อีก process ใช้ CDC ทั้งสองเขียนลงตารางเดียวกัน ค่า `published_at` ตอนเพิ่มแถวเป็นตัวกำหนดว่าใครจะส่งเหตุการณ์ของแถวนั้น การมีเวลาบันทึกไว้เพียงอย่างเดียวยังยืนยันไม่ได้ว่า Kafka ได้รับข้อความจาก CDC แล้ว

```mermaid
flowchart TD
    N0["แทรกในกล่องส่ง"] --> N1["เวลาประทับว่างเปล่า"] --> N2["แอปพลิเคชันอ้างสิทธิ์แถว"] --> N3["Confirm and update timestamp"]
    N0 --> N4["เวลาประทับถูกตั้งค่าอยู่แล้ว"] --> N5["การเผยแพร่ยอมรับการแทรก"] --> N6["Debezium"]
    N3 --> N7["อัปเดตถูกตัดออกจากการเผยแพร่"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcOutboxEventRepository.java · L48–55](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L48-L55)

```java
OutboxEvent event = jdbcClient
        .sql("""
                INSERT INTO shared.outbox_events
                    (aggregate_type, aggregate_id, event_type, payload, trace_parent, published_at)
                VALUES (:aggregateType, :aggregateId, :eventType, CAST(:payload AS jsonb), :traceParent,
                        CASE WHEN :sent THEN NOW() END)
                RETURNING id, aggregate_type, aggregate_id, event_type, payload::text,
                          published_at, created_at, trace_parent
```

[สลับโหมด](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L39-L43) ควบคุมค่า sent ที่ส่งเข้าไป โหมด app ใส่เวลาเป็น null ส่วน CDC ใส่เวลาปัจจุบันของฐานข้อมูล เฉพาะการเพิ่มแถวในโหมด app เท่านั้นที่ [ปลุกตัวทำงานแอปพลิเคชัน](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L63-L68)

[V26__outbox_publication.sql · L6–7](../../../backend/src/main/resources/db/migration/V26__outbox_publication.sql#L6-L7)

```sql
CREATE PUBLICATION wallet_outbox FOR TABLE shared.outbox_events WHERE (published_at IS NOT NULL)
    WITH (publish = 'insert');
```

Migration V26 เผยแพร่เฉพาะการเพิ่มแถวที่ระบุเวลาไว้แล้ว เมื่อแอปส่งสำเร็จแล้วกลับมาอัปเดตเวลา การแก้ไขนั้นจะไม่เข้า publication ที่รับเฉพาะการเพิ่มแถว เงื่อนไขนี้แยกผู้รับผิดชอบแต่ละแถว แต่การลองใหม่ในแต่ละทางยังทำให้เกิดข้อความซ้ำได้

## วิธีตรวจสอบ

เปรียบเทียบการแทรก CDC ที่ได้รับการยืนยัน การแทรก CDC ที่ถูกยกเลิก และการแทรกด้วยแอปพลิเคชันตามด้วยการอัปเดต มีเพียงรายการแรกเท่านั้นที่เข้ากับการเผยแพร่ [การเก็บตัวชี้วัดด้วย Prometheus](prometheus.md) ที่แข็งแรงสามารถอยู่ร่วมกับคอนเนคเตอร์ที่หยุดชะงักได้

---

ก่อนหน้า · [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](change-data-capture.md) · ถัดไป · [Logical Replication Slot และ WAL ที่ค้าง](replication-slots.md)
