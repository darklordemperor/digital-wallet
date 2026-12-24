# การติดตามคำขอข้ามบริการด้วย Jaeger

[English](../../en/concepts/jaeger.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Related · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](trace-propagation.md)

## การโอนเงินครั้งนี้ใช้เวลามากที่ขั้นตอนไหน?

Trace เชื่อมโยงการดำเนินการแบบมีเวลาเรียกว่า span การชำระเงินอาจเสร็จสิ้นการตอบกลับ HTTP ก่อนที่ตัวจัดการการแจ้งเตือนจะเริ่มก็ตาม การเชื่อมโยงการดำเนินการ outbox กับคำขอเริ่มต้นช่วยให้ผู้ทบทวนเห็นการแยกส่วนนั้น

```mermaid
flowchart TD
    N0["คำขอ HTTP"] --> N1["บริบทการติดตามที่บันทึกพร้อมกับเหตุการณ์"] --> N2["ขอบเขตลูกของกล่องออก"] --> N3["หัวข้อ Kafka"] --> N4["ขอบเขต Consumer"]
    N2 --> N5["Jaeger"]
    N4 --> N5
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

การสุ่มตัวอย่าง (Sampling) ตัดสินใจว่าคำขอใดจะถูกติดตาม การส่งออก (Export) มีการควบคุมแยกต่างหากและปิดใช้งานเป็นค่าเริ่มต้นที่นี่ การมี container Jaeger ที่ทำงานอยู่เพียงอย่างเดียวไม่ได้เปิดใช้งานการส่งออกของแอปพลิเคชัน

[OutboxEventPublisher.java · L98–106](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L98-L106)

```java
// Continue the trace of the request that wrote the row (span "outbox publish" + traceparent header).
return traceContextCodec.runInChildSpan(
        event.traceParent(),
        "outbox publish " + event.eventType(),
        (key, value) -> record.headers().add(key, value.getBytes(StandardCharsets.UTF_8)),
        () -> {
            log.info("Sending outbox event to {}", record.topic());
            return kafkaTemplate.send(record);
        });
```

ผู้เผยแพร่เริ่มต้น child span โดยใช้ parent ที่บันทึกไว้และฉีดบริบทลงในบันทึกที่ออกมานั้น Span นั้นล้อมรอบการเรียกส่งแบบไม่ซิงโครนัส การยืนยันจาก broker อาจเกิดขึ้นในภายหลัง นอกเหนือจากการเรียกนั้น

## วิธีตรวจสอบ

ติดตาม [ขั้นตอนการตรวจสอบ trace](../../observability/p1.md) เปรียบเทียบระยะเวลาของคำขอกับช่องว่างก่อน span outbox การติดตามที่หายไปอาจสะท้อนการสุ่มตัวอย่าง การส่งออกที่ปิดใช้งาน หรือ instance Jaeger ในท้องถิ่นที่เริ่มต้นใหม่

---

ก่อนหน้า · [การค้นหา Log ของคำขอด้วย Loki](loki.md) · ถัดไป · [แดชบอร์ดและหน้า Explore ของ Grafana](grafana.md)
