# การทำสำเนา Kafka และ In-Sync Replicas

[English](../../en/concepts/kafka-replication.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การดูแล Kafka

## เมื่อ Broker ล่ม คลัสเตอร์ยังรับเหตุการณ์ใหม่ได้เมื่อใด?

พาร์ติชันมีผู้นำและสามารถมีสำเนาผู้ติดตามได้ ตัวคูณการทำซ้ำ (replication factor) ขอจำนวนสำเนาที่มีอยู่ จำนวนตัวแทนที่ทำงานพร้อมกันขั้นต่ำ (minimum in-sync replica count) กำหนดขอบเขตล่างสำหรับการเขียนโดยใช้การยืนยันจากตัวแทนทั้งหมด ตัวเลขเหล่านี้ตอบคำถามต่างกัน

```mermaid
flowchart TD
    N0["ขอสำเนาสามสำเนา"] --> N1["ตรวจสอบสำเนาที่ซิงค์"]
    N1 --> N2["ซิงค์สามตัว"] --> N3["ทั้งสามยืนยัน"]
    N1 --> N4["ซิงค์สองตัว"] --> N5["ทั้งสองยืนยัน"]
    N1 --> N6["ต่ำกว่าขั้นต่ำ"] --> N7["การเผยแพร่รอการกู้คืน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.kafka-cluster.yml · L53–61](../../../docker-compose.kafka-cluster.yml#L53-L61)

```yaml
backend: &client
  environment:
    KAFKA_BOOTSTRAP_SERVERS: kafka:29092,kafka-2:29092,kafka-3:29092
    KAFKA_REPLICATION_FACTOR: 3
  depends_on:
    kafka-2: { condition: service_healthy }
    kafka-3: { condition: service_healthy }

notification: *client
```

การ overlay แบบเลือกได้จะส่งที่อยู่ของตัวกลางทั้งสามไปยังแอปพลิเคชันทั้งสองและขอสำเนาสามชุดสำหรับหัวข้อใหม่ ส่วน backend ปกติ [default](../../../backend/src/main/resources/application.yml#L120-L122) คือหนึ่ง การเปลี่ยนรายการ bootstrap เพียงอย่างเดียวไม่ได้กระจายหัวข้อที่มีอยู่ใหม่

[KafkaConfig.java · L41–46](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L41-L46)

```java
private static NewTopic topic(String name, int replicas) {
    // All but one replica must have an event before it counts as written: one broker can fail.
    TopicBuilder topic = TopicBuilder.name(name)
            .partitions(3)
            .replicas(replicas)
            .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(Math.max(1, replicas - 1)));
```

ผู้สร้างหัวข้อการแจ้งเตือนตั้งค่าค่าต่ำสุดเป็นค่าที่มากกว่าระหว่างหนึ่งและจำนวนสำเนาลบหนึ่ง [ผู้สร้างหัวข้อฝั่งหลัง](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L55-L64) ปฏิบัติตามนโยบายเดียวกัน ด้วยสำเนาสามชุดจะให้ค่าต่ำสุดสองชุด ด้วยคำยืนยันทั้งหมด สำเนาที่พร้อมทำงานปัจจุบันทุกชุดต้องยืนยัน

## วิธีตรวจสอบ

ตรวจสอบการตั้งค่าหัวข้อจริงเมื่อนำสภาพแวดล้อมกลับมาใช้ใหม่ ไฟล์อธิบายการตั้งค่าที่ขอ การฝึกฝนสามโหนดสมมติว่าสร้างหัวข้อใหม่และไม่กำหนดเวลาล้มเหลวที่วัดได้

---

ก่อนหน้า · [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](kafka-partitions.md) · ถัดไป · [Offset และการจัดสรรพาร์ทิชันใหม่](kafka-offsets.md)
