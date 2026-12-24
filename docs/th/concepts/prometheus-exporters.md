# Exporter สำหรับระบบโครงสร้างพื้นฐาน

[English](../../en/concepts/prometheus-exporters.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ตัวชี้วัดและแดชบอร์ด

## ฐานข้อมูลล่มหรือระบบติดตามผลแค่ติดต่อไม่ได้?

ตัวส่งออกอ่านการพึ่งพาและเปิดเผยการวัดสำหรับ Prometheus สิ่งนี้เพิ่มการเชื่อมต่อที่สองเพื่อสอบสวน Prometheus สามารถเข้าถึงตัวส่งออกได้ ในขณะที่ตัวส่งออกไม่สามารถเข้าถึง PostgreSQL

```mermaid
flowchart TD
    N0["Prometheus"] --> N1["ตัวส่งออก PostgreSQL"] --> N2["ฐานข้อมูลกระเป๋าเงิน"]
    N0 --> N3["ตัวส่งออกการแจ้งเตือน"] --> N4["ฐานข้อมูลการแจ้งเตือน"]
    N0 --> N5["ตัวส่งออก Kafka"] --> N6["Kafka"]
    N0 --> N7["ตัวส่งออก Redis"] --> N8["Redis"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[exporters.jobs.yml · L1–14](../../../infra/prometheus/monitoring/exporters.jobs.yml#L1-L14)

```yaml
scrape_configs:
  - job_name: wallet-postgres
    static_configs:
      # "server" is also the name of the database on it.
      - targets: ["postgres-exporter:9187"]
        labels: {server: wallet}
      - targets: ["notification-postgres-exporter:9187"]
        labels: {server: notification}
  - job_name: wallet-kafka
    static_configs:
      - targets: ["kafka-exporter:9308"]
  - job_name: wallet-redis
    static_configs:
      - targets: ["redis-exporter:9121"]
```

[การซ้อนทับการเฝ้าติดตาม](../../../docker-compose.monitoring.yml) เพิ่มเป้าหมายเหล่านี้ เป้าหมายฐานข้อมูลสองตัวมีป้าย server เพื่อแยกปัญหาในฐานข้อมูลการแจ้งเตือนออกจากปัญหาในฐานข้อมูลกระเป๋าเงิน

[dependencies.rules.yml · L4–9](../../../infra/prometheus/monitoring/dependencies.rules.yml#L4-L9)

```yaml
- alert: PostgreSQLDown
  expr: up{job="wallet-postgres"} == 0 or pg_up == 0 or absent(pg_up)
  for: 1m
  labels: {severity: critical}
  annotations:
    summary: "PostgreSQL or its exporter is unavailable: {{ $labels.server }}"
```

กฎ `PostgreSQLDown` ตรวจสอบการสคราปที่ล้มเหลว การตรวจสอบฐานข้อมูลที่ล้มเหลว และการขาดซีรีส์ `pg_up` ทั้งหมด รอหนึ่งนาที การตรวจสอบ absent เป็นระดับโลก ดังนั้นซีรีส์ที่เหลือสามารถรักษาสาขานั้นเป็นเท็จเมื่อเป้าหมายเดียวหายไป

## วิธีตรวจสอบ

เปรียบเทียบค่าเป้าหมายของ exporter กับค่าอ่านจาก `pg_up` และป้ายชื่อเซิร์ฟเวอร์ หากทั้งคู่ขาดหาย ให้ตรวจสอบว่า overlay และไฟล์งานที่สอดคล้องกันถูกโหลดก่อนจะสรุปว่าฐานข้อมูลหยุดทำงาน

---

ก่อนหน้า · [การค้นหาเป้าหมายของ Prometheus](prometheus-discovery.md) · ถัดไป · [Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95](http-histograms.md)
