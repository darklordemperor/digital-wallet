# การเฝ้าระวังหน่วยความจำ Redis และการนำคีย์ออก

[English](../../en/concepts/redis-monitoring.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · ข้อมูลสดและการดูแลระบบ

## ทำไมรายงานจึงหายจากแคชก่อนหมดอายุ TTL ได้?

คีย์สามารถหมดอายุตามปกติ ถูกล้างโดยแอปพลิเคชัน หรือถูกโยกย้ายภายใต้ความกดดันหน่วยความจำเมื่อ Redis อนุญาต สาเหตุเหล่านี้นำไปสู่การสอบสวนที่แตกต่างกัน การซ้อนทับการตรวจสอบเปิดเผยการวัดของ Redis ผ่านตัวส่งออก

```mermaid
flowchart TD
    N0["Exporter"] --> N1["การใช้หน่วยความจำเทียบกับขีดจำกัดที่กำหนด"] --> N2["คำเตือนการใช้งานสูง"]
    N0 --> N3["จำนวนกุญแจที่ถูก evict เพิ่มขึ้น"] --> N4["คำเตือนการ evict"]
    N5["รายงานที่หายไป"] --> N6["ตรวจสอบการหมดอายุและการล้างด้วยตนเอง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[dependencies.rules.yml · L84–89](../../../infra/prometheus/monitoring/dependencies.rules.yml#L84-L89)

```yaml
- alert: RedisHighMemoryUsage
  expr: redis_memory_used_bytes / (redis_memory_max_bytes > 0) > 0.8
  for: 5m
  labels: {severity: warning}
  annotations:
    summary: Redis exceeds 80% of configured maxmemory
```

การแสดงออกของหน่วยความจำสูงจะประเมินอัตราส่วนเฉพาะเมื่อค่าสูงสุดที่กำหนดเป็นบวก การใช้งานเกิน 80% เป็นเวลา 5 นาทีจะกระตุ้นคำเตือน หาก `maxmemory` เป็นศูนย์ การขาดการแจ้งเตือนนี้ไม่ได้การันตีว่าโฮสต์มีหน่วยความจำว่าง

[dependencies.rules.yml · L90–94](../../../infra/prometheus/monitoring/dependencies.rules.yml#L90-L94)

```yaml
- alert: RedisEvictionsDetected
  expr: increase(redis_evicted_keys_total[5m]) > 0
  labels: {severity: warning}
  annotations:
    summary: Redis evicted keys in the last five minutes
```

กฎข้อที่สองตรวจสอบว่า Redis รายงานคีย์ที่ถูกโยกย้ายใดๆ ใน 5 นาทีล่าสุดหรือไม่ นี่คือจำนวนระดับเซิร์ฟเวอร์ ไม่สามารถระบุรายงานหรือถังใดหายไป การหมดอายุ TTL ปกติไม่ถือเป็นโยกย้ายหน่วยความจำ

## วิธีตรวจสอบ

เปิด [แผงควบคุม Redis](../../../infra/grafana/dashboards/digital-wallet-redis.json) และ [คู่มือการไล่ข้อมูลออก](../../observability/runbook.md#redisevictionsdetected) ตรวจสอบขีดจำกัดหน่วยความจำที่มีผลและนโยบายการโยกย้ายก่อนตีความตัวนับ บริการ Compose ไม่ได้ตั้งค่าตัวเลือกใดอย่างชัดเจน

---

ก่อนหน้า · [การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด](pubsub-recovery.md) · [กลับไปที่ตัวอย่างการโอนเงิน](../concepts.md)
