# การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium

[English](../../en/concepts/change-data-capture.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การเผยแพร่และจับการเปลี่ยนแปลงข้อมูล

## ถ้าแอปไม่ได้ส่งเหตุการณ์จากแถวใหม่เอง ใครเป็นผู้ส่งแทน?

Change Data Capture หรือ CDC อ่านรายการที่ commit แล้วจาก write-ahead log ของ PostgreSQL ระบบยังคงบันทึก outbox ใน transaction เดียวกับการโอน เมื่อใช้ไฟล์ Compose เสริม Debezium จะรับหน้าที่ส่งเหตุการณ์ใหม่ของฝั่ง CDC ไปยัง Kafka

```mermaid
flowchart TD
    N0["ธุรกรรมการโอนเงิน"] --> N1["รายการออกที่ส่งแล้ว"] --> N2["บันทึกตรรกะ PostgreSQL"] --> N3["ตัวเชื่อมต่อ Debezium"] --> N4["Kafka"]
    N5["โอนเงินที่ Rollback แล้ว"] --> N6["ไม่มีเหตุการณ์ที่ส่งแล้ว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L123–128](../../../backend/src/main/resources/application.yml#L123-L128)

```yaml
outbox:
  # app: this application sends the events. cdc: Debezium does (docker-compose.cdc.yml).
  publisher: ${OUTBOX_PUBLISHER:app}
  # Events leave right after their commit; this regular run picks up what was missed (restart, Kafka outage).
  poll-delay-ms: 1000
  publish-after-commit: ${OUTBOX_PUBLISH_AFTER_COMMIT:true}
```

โหมดเริ่มต้นคือ app ที่นี่ [การบันทึกเหตุการณ์ด้วย Transactional Outbox](outbox.md) มองหาแถวที่รออยู่ overlay ตั้งค่า `OUTBOX_PUBLISHER` เป็น cdc หลังจากสร้าง replication slot การเปลี่ยนการตั้งค่าเพียงอย่างเดียวไม่สามารถเริ่ม connector ได้

[register.mjs · L10–20](../../../infra/cdc/register.mjs#L10-L20)

```javascript
'plugin.name': 'pgoutput',
'slot.name': 'wallet_outbox',
'publication.name': 'wallet_outbox',
'publication.autocreate.mode': 'disabled',
'table.include.list': 'shared.outbox_events',
// Only what is in the log. Older events were sent by the application.
'snapshot.mode': 'no_data',
// Other tables fill the log too. This tells PostgreSQL regularly how much of it is no longer needed.
'heartbeat.interval.ms': '10000',
// Wait less for more changes: the default is 500 ms.
'poll.interval.ms': '50',
```

Connector ใช้ `pgoutput` และ slot ที่มีอยู่และ publication มันเฝ้าดูเฉพาะ `shared.outbox_events` เท่านั้น โหมด snapshot ของ `no_data` ข้ามการคัดลอกเนื้อหาของตารางทางประวัติศาสตร์ แถวแอปพลิเคชันที่รออยู่ก่อนหน้านี้ยังคงต้องการเส้นทางเผยแพร่ของตัวเอง

## วิธีตรวจสอบ

ปฏิบัติตาม [การประกอบ dependencies](../../../docker-compose.cdc.yml#L30-L45) overlay เอกสารความไม่เข้ากันกับ overlay PITR และ replica สำหรับเหตุการณ์ CDC ที่ล่าช้า ตรวจสอบ [Logical Replication Slot และ WAL ที่ค้าง](replication-slots.md) ก่อนที่จะไว้วางใจจำนวนแถวที่รออยู่

---

ก่อนหน้า · [ความสอดคล้องของรายงานเมื่อประมวลผลครบ](eventual-consistency.md) · ถัดไป · [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](outbox-routing.md)
