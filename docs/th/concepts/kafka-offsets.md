# Offset และการจัดสรรพาร์ทิชันใหม่

[English](../../en/concepts/kafka-offsets.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การดูแล Kafka

## อินสแตนซ์อื่นของบริการแจ้งเตือนทำงานต่อจากตัวที่หยุดไปได้อย่างไร?

กลุ่ม Consumer ติดตามตำแหน่งในพาร์ติชันแต่ละตัวโดยใช้ออฟเซ็ต อีกอินสแตนซ์สามารถรับช่วงพาร์ติชันที่มอบหมายได้เมื่อสมาชิกหายไป ตำแหน่งที่บันทึกของกลุ่มและบันทึกเหตุการณ์ที่จัดการในฐานข้อมูลรับเข้า (inbox database) มีวัตถุประสงค์ต่างกัน

```mermaid
flowchart TD
    N0["Consumer หยุดทำงาน"] --> N1["กลุ่มจัดสรรพาร์ติชันใหม่"] --> N2["ตรวจสอบออฟเซ็ตที่บันทึกไว้"]
    N2 --> N3["ออฟเซ็ตที่ใช้ได้"] --> N4["ดำเนินการส่งต่อ"]
    N2 --> N5["ไม่มีออฟเซ็ตที่ใช้ได้"] --> N6["บันทึกที่เก็บไว้ตั้งแต่แรก"]
    N4 --> N7["ตรวจสอบเอกลักษณ์เหตุการณ์"]
    N6 --> N7
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L36–44](../../../notification-service/src/main/resources/application.yml#L36-L44)

```yaml
kafka:
  bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
  consumer:
    auto-offset-reset: earliest
    properties:
      # Default 45 s. If an instance dies, others take over its events after this time, and users wait for codes.
      session.timeout.ms: 15000
    key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
    value-deserializer: org.apache.kafka.common.serialization.StringDeserializer
```

การกำหนดค่าการแจ้งเตือนขอออฟเซ็ตที่เก่าที่สุดเมื่อไม่มีออฟเซ็ตที่ใช้งานได้ มันไม่เล่นหัวข้อทั้งหมดอีกครั้งในแต่ละครั้งเริ่มต้น เวลาหมดอายุของเซสชันที่กำหนดคือ 15 วินาที การมอบหมายใหม่ การเริ่มต้น และการประมวลผลสามารถเพิ่มเวลาหน่วงได้ ดังนั้นนี่จึงไม่ใช่กำหนดการส่งมอบ

[V1__inbox_and_mailbox.sql · L32–38](../../../notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql#L32-L38)

```sql
-- Kafka delivers at least once: the id of every handled event, written in the same transaction as its effect.
CREATE TABLE notification.processed_events (
    consumer_group VARCHAR(100) NOT NULL,
    event_id       UUID         NOT NULL,
    processed_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    PRIMARY KEY (consumer_group, event_id)
);
```

ฐานข้อมูลการแจ้งเตือนบันทึกกลุ่ม Consumer และ ID เหตุการณ์ร่วมกัน หากบันทึกกลับมาหลังจากธุรกรรมรับเข้า (inbox transaction) โอนสถานะแล้ว ระบุตัวตนนั้นช่วยให้บริการหลีกเลี่ยงการเขียนซ้ำ Kafka offsets ไม่เป็นส่วนหนึ่งของดัมพ์ PostgreSQL

## วิธีตรวจสอบ

หลังจากกู้คืน ให้เปรียบเทียบสถานะรับเข้า (inbox state) กับความคืบหน้าของ Consumer Consumer สามารถตามทันใน Kafka ในขณะที่ฐานข้อมูลที่กู้คืนใหม่ยังเก่ากว่า ตรวจสอบ [ความล่าช้าของ Consumer](../../observability/runbook.md#kafkaconsumerlaghigh) และบันทึกแอปพลิเคชันร่วมกัน

---

ก่อนหน้า · [การทำสำเนา Kafka และ In-Sync Replicas](kafka-replication.md) · ถัดไป · [การประสานงานระหว่าง Outbox Publisher](publisher-coordination.md)
