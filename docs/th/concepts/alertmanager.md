# กฎการแจ้งเตือนและ Alertmanager

[English](../../en/concepts/alertmanager.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Related · [การระงับและจัดเส้นทางแจ้งเตือน](alert-inhibition.md)

## ทำไมระบบจึงไม่ได้แจ้งเตือนทันทีที่พบการโอนเงินช้ารายการแรก?

การชำระเงินช้าเพียงครั้งเดียวไม่จำเป็นต้องกระตุ้นการแจ้งเตือน Prometheus ประเมินเงื่อนไขตามเวลา Alertmanager จัดกลุ่มการแจ้งเตือนที่ทำงานและกำหนดเวลาที่จะแจ้งเตือนผู้รับที่กำหนด

```mermaid
flowchart TD
    N0["เงื่อนไขคงอยู่เกิน 60 วินาที"] --> N1["เงื่อนไขคงอยู่เป็นเวลาสองนาที"] --> N2["Prometheus เปิดใช้งาน"] --> N3["Alertmanager จัดกลุ่มคำเตือน"] --> N4["Inbox"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[alerts.yml · L87–93](../../../infra/prometheus/alerts.yml#L87-L93)

```yaml
- alert: OutboxPublisherLagging
  expr: wallet_outbox_oldest_pending_age_seconds > 60
  for: 2m
  labels:
    severity: warning
  annotations:
    summary: "Outbox publisher lag {{ $value | humanizeDuration }}"
```

กฎนี้ต้องการให้อายุอยู่เหนือ 60 วินาทีเป็นเวลาสองนาที หากคิวค้างเคลียร์ในช่วงเวลานั้น เงื่อนไขจะรีเซ็ต กฎนี้เกี่ยวกับเหตุการณ์ที่ไม่ได้เผยแพร่ที่เก่าที่สุด ไม่ใช่ระยะเวลาของ HTTP response เดียว

[alertmanager.yml · L3–19](../../../infra/alertmanager/alertmanager.yml#L3-L19)

```yaml
route:
  receiver: inbox
  # One message for all alerts of the same name, for example the lag of three consumer groups.
  group_by: [alertname]
  # Nobody has to get up for a warning, so it waits. The critical alerts behind it (such as RedisDown) need a minute to
  # fire, and the rules below can only hold back a message that has not been sent yet.
  group_wait: 2m
  # Something joined or left the group.
  group_interval: 5m
  # Still firing and nothing changed.
  repeat_interval: 12h
  routes:
    - matchers: ['severity="critical"']
      receiver: inbox-critical
      group_wait: 10s
      group_interval: 1m
      repeat_interval: 1h
```

เส้นทางเริ่มต้นจัดกลุ่มตามชื่อการแจ้งเตือนและรอสองนาทีสำหรับการจัดกลุ่มใหม่ การแจ้งเตือนสำคัญใช้เส้นทางที่สั้นกว่า ช่วงการประเมิน การจัดกลุ่ม และการแจ้งเตือนที่มีอยู่ทั้งหมดส่งผลต่อเวลาการจัดส่ง

## วิธีตรวจสอบ

ใช้ [OutboxPublisherLagging](../../observability/runbook.md#outboxpublisherlagging) เพื่อสอบสวนข้อผิดพลาดของ Kafka และผู้เผยแพร่ ตรวจสอบว่ากฎกำลังรอหรือทำงานก่อนวินิจฉัยเส้นทางแจ้งเตือน

---

ก่อนหน้า · [แดชบอร์ดและหน้า Explore ของ Grafana](grafana.md) · ถัดไป · [การแฮชรหัสผ่านด้วย BCrypt](passwords.md) · [คู่มือตรวจสอบระบบ](../../observability/runbook.md)
