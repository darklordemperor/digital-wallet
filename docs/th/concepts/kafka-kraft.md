# Kafka Broker และ KRaft Controller

[English](../../en/concepts/kafka-kraft.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การดูแล Kafka

## Kafka หนึ่งโหนดต่างจากสามโหนดอย่างไร?

บร็อกเกอร์เก็บบันทึกและให้บริการแก่ลูกค้า ตัวควบคุมประสานข้อมูลเมตาเช่นความเป็นผู้นำพาร์ติชัน การกำหนดค่า Compose ของกระเป๋าเงินรันทั้งสองบทบาทบนแต่ละโหนด Kafka โดยใช้ KRaft ไม่มีบริการ ZooKeeper แยก

```mermaid
flowchart TD
    N0["Base Compose"] --> N1["ตัวกลางและตัวควบคุมหนึ่งตัว"]
    N2["คลัสเตอร์ซ้อนทับแบบเลือกได้"] --> N3["โหนดรวมสามโหนด"] --> N4["ตัวควบคุมส่วนใหญ่สองตัว"]
    N3 --> N5["ผู้นำพาร์ติชันและสำเนา"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.yml · L78–91](../../../docker-compose.yml#L78-L91)

```yaml
KAFKA_NODE_ID: 1
KAFKA_PROCESS_ROLES: broker,controller
# PLAINTEXT (localhost:9092) is for apps on the host; INTERNAL (kafka:29092) for containers on this network.
KAFKA_LISTENERS: PLAINTEXT://:9092,INTERNAL://:29092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092,INTERNAL://kafka:29092
KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,INTERNAL:PLAINTEXT
KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
KAFKA_NUM_PARTITIONS: 3
```

โหนดพื้นฐานมี ID 1 และเป็นเพียงผู้ลงคะแนนตัวควบคุม ผู้ฟังแยกแยะลูกค้าโฮสต์ ลูกค้าคอนเทนเนอร์ และจราจรตัวควบคุม โหนดเดียวสะดวกสำหรับการพัฒนาแต่ไม่มีเพื่อนร่วมเพื่อรับช่วงเมื่อหยุด

[docker-compose.kafka-cluster.yml · L14–26](../../../docker-compose.kafka-cluster.yml#L14-L26)

```yaml
x-broker-environment: &broker-environment
  KAFKA_PROCESS_ROLES: broker,controller
  KAFKA_LISTENERS: INTERNAL://:29092,CONTROLLER://:9093
  KAFKA_INTER_BROKER_LISTENER_NAME: INTERNAL
  KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
  KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,INTERNAL:PLAINTEXT
  # The three elect a leader among themselves; two of them must be up.
  KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093,2@kafka-2:9093,3@kafka-3:9093
  KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 3
  KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 3
  KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 2
  KAFKA_DEFAULT_REPLICATION_FACTOR: 3
  KAFKA_MIN_INSYNC_REPLICAS: 2
```

การกำหนดค่า overlay ตั้งค่าที่อยู่ผู้ลงคะแนนสามที่อยู่และการสื่อสารบร็อกเกอร์ภายใน ผู้ลงคะแนนสองคนที่พร้อมใช้งานสามารถรักษาเสียงข้างมากของตัวควบคุมได้ ควอรัมข้อมูลเมตตาดังกล่าวแตกต่างจากจำนวนสำเนาข้อมูลที่พร้อมทำงานที่จำเป็นสำหรับการเขียน

## วิธีตรวจสอบ

ใช้ [การวางซ้อน](../../../docker-compose.kafka-cluster.yml) กับลูกค้าคอนเทนเนอร์ มันรีเซ็ตพอร์ตบร็อกเกอร์โฮสต์และโฆษณาชื่อ Compose คอนเทนเนอร์สามตัวบนคอมพิวเตอร์เดียวกันสามารถสาธิตความล้มเหลวของบร็อกเกอร์แต่ยังคงแบ่งปันโดเมนความล้มเหลวของโฮนด์เดียว

---

ก่อนหน้า · [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](spa-routing.md) · ถัดไป · [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](kafka-partitions.md)
