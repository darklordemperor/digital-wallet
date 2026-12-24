# การสุ่มเก็บ Trace และส่งออกผ่าน OTLP

[English](../../en/concepts/trace-export.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · การติดตามคำขอข้ามบริการ

## ทำไมคำตอบมี Trace ID แต่กลับไม่พบข้อมูลใน Jaeger?

แอปพลิเคชันสามารถพกพารหัสติดตาม ตัดสินใจว่าจะบันทึกสแปนใดและตัดสินใจว่าจะส่งสแปนที่บันทึกไปที่ใด ขั้นตอนเหล่านี้แยกกัน OTLP เป็นโปรโตคอลที่กระเป๋าดิจิทัลใช้เพื่อส่งข้อมูลติดตามไปยังตัวรวบรวม

```mermaid
flowchart TD
    N0["บริบทคำขอ"] --> N1["การตัดสินใจตัวอย่าง"] --> N2["ขอบเขตที่บันทึกไว้"]
    N2 --> N3["เปิดใช้งานการส่งออก"] --> N4["จุดปลายทาง OTLP"] --> N5["Jaeger"]
    N2 --> N6["ปิดใช้งานการส่งออก"] --> N7["ไม่มีสำเนาระยะไกล"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L68–79](../../../backend/src/main/resources/application.yml#L68-L79)

```yaml
tracing:
  sampling:
    # Share of requests traced end to end (HTTP -> outbox -> Kafka consumers). Lower it under heavy load.
    probability: ${TRACING_SAMPLING_PROBABILITY:1.0}
  export:
    # Off unless a collector is running (docker compose --profile observability starts Jaeger on :16686).
    enabled: ${TRACING_EXPORT_ENABLED:false}
opentelemetry:
  tracing:
    export:
      otlp:
        endpoint: ${OTLP_TRACING_ENDPOINT:http://localhost:4318/v1/traces}
```

แอปพลิเคชันใช้ค่าเริ่มต้นที่ความน่าจะเป็นการสุ่มเป็น 1.0 และการส่งออกติดตามปิดอยู่ จุดปลายทางเริ่มต้นใช้ localhost สำหรับแบ็กเอนด์ที่รันบนเครื่อง ความน่าจะเป็นการสุ่มควบคุมการเลือกและไม่สามารถเปิดตัวส่งออกได้ด้วยตัวเอง

[docker-compose.yml · L117–119](../../../docker-compose.yml#L117-L119)

```yaml
# Distributed tracing: set TRACING_EXPORT_ENABLED=true with --profile observability to send spans to Jaeger.
TRACING_EXPORT_ENABLED: ${TRACING_EXPORT_ENABLED:-false}
OTLP_TRACING_ENDPOINT: ${OTLP_TRACING_ENDPOINT:-http://jaeger:4318/v1/traces}
```

Compose จัดหาที่อยู่เครือข่ายโดยใช้ชื่อบริการ Jaeger การส่งออกติดตามยังคงปิดอยู่ตามค่าเริ่มต้น [ถังการแจ้งเตือน](../../../docker-compose.yml#L153-L154) มีการตั้งค่าที่ตรงกันของตัวเอง พอร์ต UI ของ Jaeger สำหรับคนท่องดูการติดตามและพอร์ต OTLP รับข้อมูลสแปน

## วิธีตรวจสอบ

ตรวจสอบโปรไฟล์การสังเกตการณ์ ทั้งการตั้งค่าการส่งออกของกระบวนการทั้งสองและความสามารถในการเข้าถึงปลายทางใน [การเดินผ่าน tracing](../../observability/p1.md) [การตั้งค่าตัวส่งเมตริก](../../../backend/src/main/resources/application.yml#L80-L84) เก็บเมตริกบนการขูด Prometheus แยกกัน

---

ก่อนหน้า · [ความสัมพันธ์ระหว่าง Request ID กับ Trace ID](trace-correlation.md) · ถัดไป · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](trace-propagation.md)
