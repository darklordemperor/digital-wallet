# การค้นหาบริการและกระจายโหลด

[English](../../en/concepts/nginx-balancing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · nginx และการส่งข้อมูลให้เบราว์เซอร์

## nginx รู้ได้อย่างไรว่ามีอินสแตนซ์ใหม่เข้ามา?

ชื่อประกอบบริการสามารถแก้ไขเป็นหลายที่อยู่คอนเทนเนอร์ nginx รักษากลุ่ม upstream สำหรับแต่ละบริการ Java ใช้ Docker DNS เพื่อรีเฟรชกลุ่มและเลือกจากเพื่อนโดยใช้การเชื่อมต่อแบบแอคทีฟ

```mermaid
flowchart TD
    N0["ประกอบชื่อเซิร์ฟเวอร์"] --> N1["DNS ของ Docker"] --> N2["กลุ่ม upstream ของ nginx"] --> N3["การเชื่อมต่อที่น้อยที่สุด"]
    N3 --> N4["อินสแตนซ์ A"]
    N3 --> N5["อินสแตนซ์ B"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[nginx-upstreams.conf · L1–12](../../../frontend/nginx-upstreams.conf#L1-L12)

```nginx
# All instances of the two applications. "resolve" asks Docker's DNS again, so new instances join without a reload.
resolver 127.0.0.11 valid=5s ipv6=off;
upstream backend {
    zone backend 64k;
    least_conn;
    server backend:8080 resolve;
}
upstream notification {
    zone notification 64k;
    least_conn;
    server notification:8090 resolve;
}
```

ช่วงเวลาการรีเฟรชของ resolver ที่กำหนดไว้คือห้าวินาที แต่ละ upstream มีโซนร่วมกันและใช้ least_conn ที่อยู่ใหม่สามารถค้นพบได้โดยไม่ต้องแก้ไขไฟล์ nginx เพื่อนที่เลือกขึ้นอยู่กับดังนั้นคำขอต่อเนื่องอาจไปถึงอินสแตนซ์ที่แตกต่างกัน

[docker-compose.yml · L174–182](../../../docker-compose.yml#L174-L182)

```yaml
notification:
  profiles: ["app"]
  build: ./notification-service
  # No container_name: there can be several. Kafka shares its three partitions between them, so more than three
  # do not help. Another number without a restart: docker compose --profile app up -d --scale notification=3
  deploy:
    replicas: ${NOTIFICATION_REPLICAS:-1}
  environment:
    DB_URL: jdbc:postgresql://notification-postgres:5432/notification
```

จำนวนสำเนาการแจ้งเตือนเริ่มต้นที่หนึ่ง อินสแตนซ์มากขึ้นสามารถเป็นเจ้าของการเชื่อมต่อเบราว์เซอร์ Kafka ยังคงมีขีดจำกัดแยกตามพาร์ติชันว่าอินสแตนซ์สามารถบริโภคหัวข้อเดียวอย่างแอคทีฟในกลุ่มได้กี่อินสแตนซ์

## วิธีตรวจสอบ

เปรียบเทียบ [การกระจายข้อความด้วย Redis Pub/Sub](redis.md) กับ [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](kafka-partitions.md) การเชื่อมต่อเบราว์เซอร์และการส่งผ่าน Kafka อาจลงบนอินสแตนซ์ต่างกัน การค้นพบ DNS เพียงอย่างเดียวไม่สามารถส่งการอัปเดตแบบเรียลไทม์ข้ามอินสแตนซ์เหล่านั้นได้

---

ก่อนหน้า · [การใช้ nginx เป็น Reverse Proxy](nginx-proxy.md) · ถัดไป · [การส่ง SSE ผ่าน nginx](nginx-streaming.md)
