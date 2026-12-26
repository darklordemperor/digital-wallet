# บทบาทของ Redis ในสองบริการ

[English](../../en/concepts/redis-roles.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การตั้งค่า Redis

## ระบบกระเป๋าเงินเก็บอะไรไว้ใน Redis บ้าง?

Backend ใช้ Redis เก็บรายงานรายเดือนไว้ใช้ซ้ำและนับโควตาคำขอร่วมกัน บริการแจ้งเตือนใช้ Redis นับโควตาของตัวเองและกระจายข้อมูลสดไปยัง instance อื่น ส่วนยอดเงิน รายการใน ledger และข้อความแจ้งเตือนที่ต้องเก็บถาวรอยู่ใน PostgreSQL การเปิด Redis เพียงอย่างเดียวไม่ได้เปิดใช้ทุกฟีเจอร์

```mermaid
flowchart TD
    N0["Backend"] --> N1["แคชรายงาน"]
    N0 --> N2["อัตราจำกัดของกระเป๋าเงิน"]
    N3["บริการแจ้งเตือน"] --> N4["อัตราจำกัดการแจ้งเตือน"]
    N3 --> N5["ช่องสัญญาณสด"]
    N1 --> N6["Redis"]
    N2 --> N6
    N4 --> N6
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.yml · L147–157](../../../docker-compose.yml#L147-L157)

```yaml
# Shared rate-limit buckets, so all instances enforce the same budgets.
RATE_LIMIT_STORE: redis
# Only load tests turn the limits off.
RATE_LIMIT_ENABLED: ${RATE_LIMIT_ENABLED:-true}
# E2E runs (verify-all.ps1, e2e.yml) raise this; real deployments keep the default 10 logins/min per IP.
RATE_LIMIT_AUTH_PER_MINUTE: ${RATE_LIMIT_AUTH_PER_MINUTE:-10}
RATE_LIMIT_REFRESH_PER_MINUTE: ${RATE_LIMIT_REFRESH_PER_MINUTE:-60}
REDIS_HOST: redis
REDIS_HEALTH_ENABLED: "true"
# Monthly summary report cache shared through Redis (falls back to the database if Redis fails).
CACHE_STORE: redis
```

โปรไฟล์แอป Compose เลือก Redis สำหรับทั้งที่เก็บข้อมูลเบื้องหลัง ด้วยเบื้องหลังที่รันบนโฮสต์ [ร้านเก็บรายงาน](../../../backend/src/main/resources/application.yml#L170-L173) และ [ร้านจำกัด](../../../backend/src/main/resources/application.yml#L180-L183) จะตั้งค่าเป็นหน่วยความจำโดยค่าเริ่มต้น การเปลี่ยนหนึ่งไม่ได้เปลี่ยนอีกตัว

[application.yml · L119–127](../../../notification-service/src/main/resources/application.yml#L119-L127)

```yaml
redis:
  # Needed with more than one instance: shares the request budgets and passes on
  # live updates. Off: this is the only instance.
  enabled: ${REDIS_ENABLED:false}
rate-limit:
  enabled: ${RATE_LIMIT_ENABLED:true}
  # Per user.
  requests-per-minute: 240
  stream-per-minute: 30
```

บริการแจ้งเตือนใช้สวิตช์เดียวสำหรับสมาชิก Redis และขีดจำกัดคำขอร่วมกัน ค่าเริ่มต้นของตัวเองคือปิด [Compose ทำให้เกิดสิ่งนั้น](../../../docker-compose.yml#L196-L197) สำหรับคอนเทนเนอร์ บริการแจ้งเตือนสามารถทำงานได้ด้วยตัวเองพร้อมขีดจำกัดท้องถิ่นและการจัดส่งสดแบบท้องถิ่น

## วิธีตรวจสอบ

ก่อนสอบสวนคีย์ที่หายไป ให้ระบุบริการและการตั้งค่าที่มีผล เปรียบเทียบ [เส้นทางหยุดทำงานสามเส้นทาง](../concepts.md#redis-and-caching) รายงานที่เก็บไว้ที่ท้องถิ่นสามารถอธิบายการชนแคชแม้ว่าไม่มีคีย์ Redis ก็ตาม

---

ก่อนหน้า · [การติดตามงานค้างของ Kafka Consumer](consumer-lag.md) · ถัดไป · [การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า](redis-keys.md)
