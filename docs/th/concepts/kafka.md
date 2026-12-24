# เหตุการณ์และกลุ่มผู้บริโภคใน Kafka

[English](../../en/concepts/kafka.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · โครงสร้างพื้นฐานและการส่งข้อมูล

## บริการแจ้งเตือนรู้ได้อย่างไรว่ามีการโอนเงิน?

Kafka เก็บเหตุการณ์ภายใต้หัวข้อที่มีชื่อ กลุ่ม Consumer ทำให้สำเนาที่ทำงานของบริการหนึ่งแบ่งปันงานได้ กลุ่มที่แตกต่างกันสามารถประมวลผลหัวข้อเดียวกันเพื่อวัตถุประสงค์ที่แยกกัน เช่น การรายงาน

```mermaid
flowchart TD
    N0["ผู้เผยแพร่หลังบ้าน"] --> N1["หัวข้อการโอนเสร็จสิ้น"]
    N1 --> N2["กลุ่มแจ้งเตือน"] --> N3["Inbox"]
    N1 --> N4["กลุ่มสรุป"] --> N5["ยอดรวมรายวัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OutboxEventPublisher.java · L97–106](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L97-L106)

```java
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

ผู้เผยแพร่ใส่ตัวระบุเหตุการณ์ในหัวของบันทึก นำข้อมูลการติดตามและส่งบันทึกแบบอะซิงโครนัส ตัวระบุติดตามข้อความเฉพาะผ่านครั้งลองใหม่

[NotificationConsumers.java · L59–66](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L59-L66)

```java
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    log.info("Processing transfer notification from {}", record.topic());
    TransferCompleted event = objectMapper.readValue(record.value(), TransferCompleted.class);
    if (!isNew(record, event.transferId())) {
        return;
    }
```

ผู้รับฟังเลือกหัวข้อและกลุ่ม ถอดรหัสเหตุการณ์ และตัดสินใจว่าจะดำเนินการต่อหรือไม่ หลายอินสแตนซ์ในกลุ่มนี้แบ่งปันพาร์ติชัน การส่งซ้ำยังอาจถึงผู้รับฟังได้ ดังนั้นตัวจัดการจึงตรวจสอบเหตุการณ์ก่อนเขียน

## วิธีตรวจสอบ

ดู [การแบ่งงานด้วย Kafka Consumer Group](kafka-consumer-groups.md) และ [คีย์ของข้อความ รหัสเหตุการณ์ และ Offset](kafka-event-identity.md) เปรียบเทียบ [สัญญาเหตุการณ์](../../events) กับฟิลด์ที่บริการแจ้งเตือนบริโภค ส่วน [การทดสอบ Consumer สรุป](../../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java) แสดงการใช้งานเหตุการณ์ชำระเงินแบบเดียวกันอีกวิธีหนึ่ง

---

ก่อนหน้า · [การบันทึกเหตุการณ์ด้วย Transactional Outbox](outbox.md) · ถัดไป · [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md)
