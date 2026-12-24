# ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด

[English](../../en/concepts/event-retention.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การดูแล Kafka

## หลังส่งข้อความแล้ว ระบบยังเก็บไว้นานเท่าไร?

มีสำเนาหลายชุดที่มีอายุการใช้งานแยกกัน PostgreSQL เก็บแถวในกล่องส่งงาน (outbox) เพื่อให้งานยังคงอยู่ได้แม้ตัวกลาง (broker) ล้มเหลว Kafka เก็บบันทึกที่ส่งให้ผู้ใช้แล้ว (delivered records) ไว้ และฐานข้อมูลการแจ้งเตือนเป็นเจ้าของรายการในกล่องรับ (inbox) แยกต่างหาก การลบสำเนาหนึ่งชุดไม่ได้ทำให้สำเนาอื่นหายไป

```mermaid
flowchart TD
    N0["เหตุการณ์ที่ทำรายการแล้ว"] --> N1["Outbox ที่รอดำเนินการ"] --> N2["บันทึก Kafka"]
    N1 --> N3["แถว Outbox ที่ได้รับการยืนยัน"] --> N4["มีสิทธิ์ทำความสะอาดหลังจากจุดตัด"]
    N2 --> N5["การเก็บรักษาหัวข้อ"]
    N2 --> N6["ฐานข้อมูลกล่องจดหมาย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcOutboxEventRepository.java · L108–124](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L108-L124)

```java
public int deletePublishedBefore(Instant cutoff, int limit) {
    // Unpublished rows (published_at IS NULL) never match, so pending events are never lost.
    return jdbcClient
            .sql("""
                    DELETE FROM shared.outbox_events
                    WHERE id IN (
                        SELECT id
                        FROM shared.outbox_events
                        WHERE published_at < :cutoff
                        ORDER BY published_at ASC
                        LIMIT :limit
                        FOR UPDATE SKIP LOCKED
                    )
                    """)
            .param("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC))
            .param("limit", limit)
            .update();
```

ใน [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](outbox-routing.md) เวลาประทับถูกตั้งค่าตอนใส่ข้อมูล ดังนั้นการตรวจสอบสิทธิ์การทำความสะอาดเพียงอย่างเดียวไม่สามารถพิสูจน์การส่งได้ การลบจะเลือกชุดแถวที่เผยแพร่แล้วจำนวนจำกัดก่อนจุดตัด แถวที่ยังรอการเผยแพร่มีเวลาเผยแพร่เป็น null และจะถูกยกเว้น SKIP LOCKED ช่วยให้กระบวนการทำความสะอาดหลีกเลี่ยงแถวที่กำลังใช้งานอยู่ ค่าเริ่มต้นของ [การตั้งค่า outbox](../../../backend/src/main/resources/application.yml#L123-L130) คือเจ็ดวันและการทำความสะอาดแบบกำหนดเวลา

[KafkaConfig.java · L41–48](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L41-L48)

```java
topic(NOTIFICATION_REQUESTED_TOPIC, replicas).build(),
// Emails can hold one-time codes, which are useless after minutes: do not keep them for a week.
topic(EMAIL_REQUESTED_TOPIC, replicas)
        .config(
                TopicConfig.RETENTION_MS_CONFIG,
                String.valueOf(Duration.ofDays(1).toMillis()))
        .build(),
topic(TRANSFER_COMPLETED_TOPIC, replicas).build(),
```

ส่วนหลังขอการตั้งค่าการเก็บรักษาหนึ่งวันโดยเฉพาะสำหรับหัวข้อ email-request การตั้งค่านี้แยกต่างหากจากอายุการใช้งานของรหัสอนุมัติ อายุการใช้งานของหัวข้ออื่น และเนื้อหาของกล่องจดหมายจำลอง

## วิธีตรวจสอบ

เปรียบเทียบ [วงจร batch](../../../backend/src/main/java/com/example/wallet/shared/application/usecase/BatchDelete.java#L12-L25) กับคำสั่งลบ การคอมมิตขนาดเล็กช่วยลดเวลาที่ใช้ถือล็อก ทั้งการตั้งค่าการเก็บรักษาและตารางเวลาการทำความสะอาดไม่การันตีช่วงเวลาการลบที่แน่นอน

---

ก่อนหน้า · [การประสานงานระหว่าง Outbox Publisher](publisher-coordination.md) · ถัดไป · [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](logical-backups.md)
