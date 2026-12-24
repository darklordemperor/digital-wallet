# Logical Replication Slot และ WAL ที่ค้าง

[English](../../en/concepts/replication-slots.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การเผยแพร่และจับการเปลี่ยนแปลงข้อมูล

## เมื่อ Debezium หลุดการเชื่อมต่อ อะไรช่วยเก็บข้อมูลที่ยังอ่านไม่ถึง?

ช่องการจำลองเชิงตรรกะติดตามความคืบหน้าผ่านบันทึกฐานข้อมูล PostgreSQL รักษาข้อมูลบันทึกที่ผู้อ่านอาจยังต้องการอยู่ นั่นทำให้คอนเนคเตอร์สามารถกลับมาทำงานต่อได้ แต่ข้อมูลที่เก็บไว้สามารถเติบโตขึ้นในขณะที่ผู้อ่านหยุดทำงาน

```mermaid
flowchart TD
    N0["PostgreSQL เขียน WAL"] --> N1["สล็อตเก็บบันทึกที่จำเป็น"]
    N2["ตัวเชื่อมต่อที่ใช้งานอยู่"] --> N3["ความคืบหน้าพัฒนาไป"] --> N4["บันทึกเก่าสามารถปล่อยได้"]
    N5["ตัวเชื่อมต่อที่หยุดทำงาน"] --> N6["บันทึกที่เก็บไว้เติบโตขึ้น"] --> N7["ความกดดันในการจัดเก็บ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[slot.sh · L7–8](../../../infra/cdc/slot.sh#L7-L8)

```bash
SELECT pg_create_logical_replication_slot('wallet_outbox', 'pgoutput')
WHERE NOT EXISTS (SELECT FROM pg_replication_slots WHERE slot_name = 'wallet_outbox');
```

สคริปต์ตั้งค่าสร้างช่อง `wallet_outbox` หากขาดหายไป ช่อง [ความสัมพันธ์การเริ่มต้นของ backend](../../../docker-compose.cdc.yml#L30-L35) วางตำแหน่งการสร้างช่องไว้ก่อนส่วนหลัง ส่วนช่องติดตามตำแหน่ง ในขณะที่ [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](outbox-routing.md) เลือกการแทรกที่มีสิทธิ์

[cdc.rules.yml · L6–17](../../../infra/prometheus/cdc/cdc.rules.yml#L6-L17)

```yaml
- alert: OutboxSlotInactive
  expr: pg_replication_slots_active{slot_name="wallet_outbox"} == 0
  for: 1m
  labels: {severity: critical}
  annotations:
    summary: "Debezium does not read the log: events wait, and PostgreSQL keeps its log until the disk is full"
- alert: OutboxSlotLagging
  expr: pg_replication_slots_pg_wal_lsn_diff{slot_name="wallet_outbox"} > 256 * 1024 * 1024
  for: 5m
  labels: {severity: warning}
  annotations:
    summary: "Debezium is {{ $value | humanize1024 }}B of log behind"
```

เมื่อเปิด CDC และระบบติดตาม หาก slot หยุดทำงานหนึ่งนาทีจะอยู่ในระดับวิกฤต หากระยะห่างที่รายงานเกิน 256 MiB ต่อเนื่องห้านาทีจะมีคำเตือน ค่านี้วัดตำแหน่งใน log และการทำงานของ slot จึงใช้บอกจำนวนรายการโอนที่ยังไม่ส่งไม่ได้

## วิธีตรวจสอบ

เปรียบเทียบ [OutboxSlotInactive](../../observability/runbook.md#outboxslotinactive) และ [OutboxSlotLagging](../../observability/runbook.md#outboxslotlagging) ตัวอ่านที่เชื่อมต่ออาจล้าหลัง การทิ้งช่องจะทิ้งตำแหน่งการกู้คืนและไม่ปลอดภัยในฐานะการตอบสนองตามปกติต่อความล่าช้า

---

ก่อนหน้า · [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](outbox-routing.md) · ถัดไป · [Kafka Connect และตำแหน่งการอ่านต้นทาง](kafka-connect.md)
