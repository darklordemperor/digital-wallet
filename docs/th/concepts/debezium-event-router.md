# การจัดเส้นทางเหตุการณ์ด้วย Debezium

[English](../../en/concepts/debezium-event-router.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การเผยแพร่และจับการเปลี่ยนแปลงข้อมูล

## Listener เดียวกันอ่านข้อความจากผู้ส่งทั้งสองแบบได้ไหม?

ทั้งสองเส้นทางต้องตกลงกันเกี่ยวกับปลายทาง คีย์บันทึก เนื้อหาข้อความ และตัวตนเหตุการณ์ การเชื่อมต่อใช้การแปลง outbox กับข้อมูลฐานข้อมูลที่เปลี่ยนแปลง เพื่อให้ Consumer สามารถอ่านเหตุการณ์กระเป๋าเงินต่อไปแทนการตีความซองข้อมูลฐานข้อมูลที่เปลี่ยนแปลง

```mermaid
flowchart TD
    N0["ประเภทเหตุการณ์ Outbox"] --> N1["Topic"]
    N2["ID Aggregate"] --> N3["Kafka key"]
    N4["โหลด JSON"] --> N5["ค่าของบันทึก"]
    N6["Row ID"] --> N7["หัวข้อ Event ID"]
    N8["บริบทติดตามที่เก็บไว้"] --> N9["หัวข้อติดตาม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[register.mjs · L23–29](../../../infra/cdc/register.mjs#L23-L29)

```javascript
transforms: 'outbox',
'transforms.outbox.type': 'io.debezium.transforms.outbox.EventRouter',
'transforms.outbox.route.by.field': 'event_type',
'transforms.outbox.route.topic.replacement': '${routedByValue}',
'transforms.outbox.table.field.event.key': 'aggregate_id',
'transforms.outbox.table.field.event.type': 'event_type',
'transforms.outbox.table.fields.additional.placement': 'id:header:X-Event-Id,trace_parent:header:traceparent',
```

ตัวกำหนดเส้นทางได้หัวข้อจาก `event_type` และคีย์จาก `aggregate_id` การวางตำแหน่งเพิ่มเติมแมป ID แถวไปยัง `X-Event-Id` และบริบทที่เก็บไว้ไปยัง `traceparent` ส่วน [predicate](../../../infra/cdc/register.mjs#L30-L37) จำกัดการแปลงเฉพาะสตรีม outbox ทิ้ง heartbeat ของตัวเชื่อมต่อไว้ข้างนอก

[OutboxEventPublisher.java · L94–106](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L94-L106)

```java
private CompletableFuture<?> send(OutboxEvent event) throws Exception {
    ProducerRecord<String, String> record =
            new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
    record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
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

ผู้เผยแพร่ Java ใช้ฟิลด์ตรรกะเดียวกัน สร้างช่วงผู้ผลิตเมื่อมีบริบท การเชื่อมต่อส่งต่อผู้ปกครองที่เก็บไว้โดยตรง ดังนั้นร่องรอยจึงอาจมีโครงสร้างช่วงที่แตกต่างกันแม้ Consumer จะเห็น ID เหตุการณ์เดียวกัน

## วิธีตรวจสอบ

เปรียบเทียบหัวข้อ คีย์ JSON ที่ถอดรหัส และ ID เหตุการณ์ก่อน เปรียบเทียบ Trace ID แยกจาก Span ID โดยใช้ [การส่งต่อ Trace ผ่าน Outbox และ Kafka](trace-propagation.md) การคาดหวังให้สตริง `traceparent` เหมือนกันจะทำให้สับสนระหว่างความต่อเนื่องของร่องรอยกับช่วงที่เหมือนกัน

---

ก่อนหน้า · [Kafka Connect และตำแหน่งการอ่านต้นทาง](kafka-connect.md) · ถัดไป · [การลองใหม่ของ Listener และการเว้นช่วงคงที่](kafka-retries.md)
