# โปรไฟล์และไฟล์เสริมของ Docker Compose

[English](../../en/concepts/compose-profiles.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · Docker และการดูแลระบบขณะทำงาน

## แต่ละสถานการณ์ต้องเปิดคอนเทนเนอร์ใดบ้าง?

ไฟล์ฐานทำให้ผู้พัฒนาสามารถรันกระบวนการ Java และ Angular บนโฮสต์โดยยังคงโครงสร้างพื้นฐานใน Docker โปรไฟล์เลือกกลุ่มบริการเพิ่มเติม ไฟล์ทับซ้อนจัดเตรียมคำจำกัดความเพิ่มเติมหรือแทนที่การตั้งค่าสำหรับแบบฝึกหัดเฉพาะ

```mermaid
flowchart TD
    N0["Base Compose"] --> N1["PostgreSQL databases และ Kafka และ Redis"]
    N0 --> N2["โปรไฟล์แอป"] --> N3["Backend และ notification และ frontend"]
    N0 --> N4["โปรไฟล์ Observability"] --> N5["บริการตรวจสอบ"]
    N0 --> N6["ไฟล์ Compose เพิ่มเติม"] --> N7["การกำหนดค่าที่แก้ไขแล้ว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.yml · L115–123](../../../docker-compose.yml#L115-L123)

```yaml
backend:
  profiles: ["app"]
  build: ./backend
  # No container_name: there can be several, which share the work through the database, Kafka and Redis.
  # They need the same JWT_PRIVATE_KEY. New version without an outage: scripts/rolling-update.ps1.
  deploy:
    replicas: ${BACKEND_REPLICAS:-1}
  # After SIGTERM it takes no new requests and ends the current ones (at most 30 s) before it is killed.
  stop_grace_period: 40s
```

เบื้องหลังเป็นส่วนหนึ่งของโปรไฟล์แอป จำนวนสำเนาเริ่มต้นคือหนึ่ง และบริการไม่มีชื่อภาชนะที่ตายตัวดังนั้น Compose จึงสามารถรันสำเนาเพิ่มเติมได้ บริการแจ้งเตือนและส่วนหน้ายังแบ่งปันโปรไฟล์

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

ทับซ้อน Kafka แทนที่รายการเริ่มต้นโบรกเกอร์สำหรับบริการ Java ทั้งสองและตั้งค่าปัจจัยการจำลองที่ต้องการเป็นสาม นอกจากนี้ยังประกาศการพึ่งพาสุขภาพโบรกเกอร์เพิ่มเติม การเปลี่ยนแปลงนี้ต้องการไฟล์ทับซ้อนแม้ว่าโปรไฟล์แอปจะเปิดใช้งานอยู่แล้ว

## วิธีตรวจสอบ

จากรากของคลังข้อมูลเปรียบเทียบ `docker compose config --services` กับ `docker compose -f docker-compose.yml -f docker-compose.kafka-cluster.yml --profile app config --services` คำสั่งเหล่านี้ตรวจสอบโมเดลโดยไม่ต้องเริ่มหรือแทนที่บริการ

---

ก่อนหน้า · [การสร้าง Docker Image แบบหลายขั้น](docker-images.md) · ถัดไป · [Docker Volume และการแยกข้อมูลฐานข้อมูล](docker-volumes.md)
