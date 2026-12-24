# การลองใหม่ของ Listener และการเว้นช่วงคงที่

[English](../../en/concepts/kafka-retries.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การลองใหม่และการกู้คืน

## เมื่อประมวลผลไม่สำเร็จ ทุกเหตุการณ์จะถูกลองทั้งหมดสามครั้งไหม?

ความล้มเหลวชั่วคราวของ Listener สามารถเคลียร์ได้ในครั้งถัดไป แอปพลิเคชันทั้งสองกำหนดการหยุดพักคงที่สำหรับข้อยกเว้นที่ลองใหม่ได้ ข้อยกเว้นที่จัดประเภทว่าไม่ลองใหม่สามารถไปโดยตรงสู่การกู้คืน การลองใหม่ของ Listener ทำการประมวลผลข้อความที่มีอยู่ซ้ำ โดยไม่ส่งการโอนย้ายใหม่

```mermaid
flowchart TD
    N0["ความล้มเหลวของ Listener"] --> N1["Retryable"] --> N2["Wait 500 ms"] --> N3["ลองใหม่หนึ่งครั้ง"] --> N4["ยังคงล้มเหลว"] --> N5["รออีก 500 มิลลิวินาที"] --> N6["ลองใหม่ครั้งที่สอง"] --> N7["กู้คืนหลังความล้มเหลว"]
    N0 --> N8["Non-retryable"] --> N7
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[KafkaConfig.java · L66–73](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L66-L73)

```java
@Bean
CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate, MeterRegistry meterRegistry) {
    DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
            kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
    // Initial attempt + 2 retries (500ms apart) before routing to DLT; count every dead-lettered record.
    return new DefaultErrorHandler(
            (record, ex) -> {
                recoverer.accept(record, ex);
```

Backend ติดตั้งผู้เผยแพร่การกู้คืนกับตัวจัดการข้อผิดพลาด ผู้เผยแพร่ส่งไปยังหัวข้อเดิมด้วยนามสกุล .DLT และรักษาหมายเลข partition ไว้ การจัดการที่ประสบความสำเร็จในครั้งใดก็แล้วแต่จะสิ้นสุดลำดับการลองใหม่

[KafkaConfig.java · L69–78](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L69-L78)

```java
            record.partition(),
            record.offset(),
            NestedExceptionUtils.getMostSpecificCause(ex)
                    .getClass()
                    .getSimpleName());
    meterRegistry
            .counter("wallet.kafka.dlt.records", "topic", record.topic())
            .increment();
},
new FixedBackOff(500L, 2L));
```

บริการการแจ้งเตือนใช้การลดเวลาคงที่เดียวกันกับ [ฝั่งหลัง](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L83-L87) การลองใหม่สองครั้งหลังจากการลองครั้งแรกหมายถึงสูงสุดสามครั้งในนโยบายนี้ การหยุดพักสองครั้งเพียงอย่างเดียวรวมเป็นหนึ่งวินาที งานของ Handler และการกู้คืนเพิ่มเวลา

## วิธีตรวจสอบ

[การทดสอบเหตุการณ์ที่ผิดปกติ](../../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java#L153-L177) ตรวจสอบปลายทางจดหมายตาย การสังเกตเพียงอย่างเดียวไม่สามารถกำหนดจำนวนการลองใหม่ที่แน่นอนได้ เปรียบเทียบการกู้คืนของ Listener กับ [การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน](at-least-once.md) ซึ่งเกิดขึ้นที่ขอบเขตที่ก่อนหน้านี้

---

ก่อนหน้า · [การจัดเส้นทางเหตุการณ์ด้วย Debezium](debezium-event-router.md) · ถัดไป · [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](dead-letter-topics.md)
