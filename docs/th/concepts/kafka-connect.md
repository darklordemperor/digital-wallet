# Kafka Connect และตำแหน่งการอ่านต้นทาง

[English](../../en/concepts/kafka-connect.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การเผยแพร่และจับการเปลี่ยนแปลงข้อมูล

## ถ้า Connector หยุดหลังส่งข้อความสำเร็จจะเกิดอะไรขึ้น?

Kafka Connect รันงาน Debezium และจัดเก็บการตั้งค่า ความคืบหน้าของแหล่งข้อมูล และสถานะใน internal Kafka topics แยกกัน ความคืบหน้าของแหล่งข้อมูลตอบคำถามว่า connector อ่าน PostgreSQL ไปไกลแค่ไหนแล้ว ส่วน consumer group offset ตอบคำถามว่า downstream listener อ่าน Kafka ไปไกลแค่ไหนแล้ว

```mermaid
flowchart TD
    N0["บันทึกฐานข้อมูล"] --> N1["งานเชื่อมต่อ"] --> N2["ส่งบันทึก Kafka"] --> N3["เก็บความคืบหน้าของแหล่งที่มา"]
    N2 --> N4["ล้มเหลวก่อนบันทึกความคืบหน้า"] --> N5["การส่งซ้ำที่เป็นไปได้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.cdc.yml · L47–58](../../../docker-compose.cdc.yml#L47-L58)

```yaml
connect:
  profiles: ["app"]
  image: quay.io/debezium/connect:3.4
  environment:
    BOOTSTRAP_SERVERS: kafka:29092
    GROUP_ID: wallet-connect
    CONFIG_STORAGE_TOPIC: wallet-connect-configs
    OFFSET_STORAGE_TOPIC: wallet-connect-offsets
    STATUS_STORAGE_TOPIC: wallet-connect-status
    # The position in the log. It is written after the messages, so after a crash some are sent twice.
    CONNECT_OFFSET_FLUSH_INTERVAL_MS: 5000
    CONNECT_CONNECTOR_CLIENT_CONFIG_OVERRIDE_POLICY: All
```

worker ใช้ `wallet-connect` เป็นกลุ่มของมัน ช่วงเวลา flush offset ของมันคือ 5,000 ms การตั้งค่านี้เปิดหน้าต่างที่ข้อความถูกส่งไปแล้วแต่ความคืบหน้าของแหล่งข้อมูลยังไม่ได้บันทึกไว้ มันไม่ได้กำหนดเวลาส่งสูงสุด

[register.mjs · L42–56](../../../infra/cdc/register.mjs#L42-L56)

```javascript
const put = await fetch(`${connector}/config`, {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(config),
});
if (!put.ok) throw new Error(`${put.status} ${await put.text()}`);
for (let i = 0; i < 60; i++) {
  const response = await fetch(`${connector}/status`);
  const status = response.ok ? await response.json() : {};
  const task = status.tasks?.[0];
  if (task?.state === 'RUNNING') {
    console.log('The connector is running');
    process.exit(0);
  }
  if (task?.state === 'FAILED') throw new Error(task.trace);
```

สคริปต์การลงทะเบียนอัปเดตการตั้งค่า connector และ poll สถานะงาน การขอการตั้งค่าที่สำเร็จและงาน `RUNNING` เป็นการตรวจสอบที่แยกกัน ไม่มีตัวใดยืนยันว่าชำระเงินเฉพาะรายการใดไปถึงผู้รับแล้ว

## วิธีตรวจสอบ

ตรวจสอบ [การพึ่งพาการลงทะเบียน](../../../docker-compose.cdc.yml#L71-L83) สำหรับบันทึกที่หายไป ให้แยกงานล้มเหลวจาก [Logical Replication Slot และ WAL ที่ค้าง](replication-slots.md) และ [การติดตามงานค้างของ Kafka Consumer](consumer-lag.md) งานที่เริ่มใหม่สามารถเผยแพร่เหตุการณ์ที่ส่งไปแล้ว

---

ก่อนหน้า · [Logical Replication Slot และ WAL ที่ค้าง](replication-slots.md) · ถัดไป · [การจัดเส้นทางเหตุการณ์ด้วย Debezium](debezium-event-router.md)
