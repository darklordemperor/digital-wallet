# การลองใหม่และ Dead Letter Topic ใน Kafka

[English](../../en/concepts/dead-letter.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การรับมือเมื่อ API ขัดข้อง

## ถ้า Consumer ประมวลผลข้อความเดิมไม่สำเร็จซ้ำ ๆ จะทำอย่างไร?

Consumer อาจพบบันทึกที่ประมวลผลไม่ได้ เบื้องหลังกำหนดการลองใหม่สำหรับความล้มเหลวที่มีสิทธิ์และหัวข้อแยกสำหรับบันทึกที่ส่งไปยังการกู้คืน ผู้ปฏิบัติงานสามารถตรวจสอบบันทึกที่แยกส่วนได้โดยไม่ต้องพิจารณาการชำระเงินเป็นโอนใหม่

```mermaid
flowchart TD
    N0["ความล้มเหลวของ Listener"] --> N1["ความผิดพลาดที่สามารถทำใหม่ได้"] --> N2["งบประมาณการทำใหม่"]
    N2 --> N3["สำเร็จ"] --> N4["Continue"]
    N2 --> N5["Exhausted"] --> N6["ผู้เผยแพร่การกู้คืน"] --> N7["Original topic plus .DLT"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[KafkaConfig.java · L67–73](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L67-L73)

```java
CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate, MeterRegistry meterRegistry) {
    DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
            kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
    // Initial attempt + 2 retries (500ms apart) before routing to DLT; count every dead-lettered record.
    return new DefaultErrorHandler(
            (record, ex) -> {
                recoverer.accept(record, ex);
```

ผู้เผยแพร่การกู้คืนเบื้องหลังได้แหล่งปลายทางจากหัวข้อแหล่งที่มาและรักษาหมายเลขพาร์ติชันไว้ บันทึกจดหมายตายบ่งชี้ปัญหาของ Consumer การโอนเดิมอาจได้ commit ไปแล้ว

[KafkaConfig.java · L83–88](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L83-L88)

```java
                meterRegistry
                        .counter("wallet.kafka.dlt.records", "topic", record.topic())
                        .increment();
            },
            new FixedBackOff(500L, 2L));
}
```

ความล่าช้าคงที่คือ 500 มิลลิวินาทีพร้อมกับการลองใหม่สองครั้งหลังจากการพยายามครั้งแรกสำหรับความล้มเหลวที่ลองใหม่ ตัวจัดการเพิ่มตัวนับเฉพาะหัวข้อบนการกู้คืน [การลองใหม่ของ Listener และการเว้นช่วงคงที่](kafka-retries.md) ยังกำหนดความล่าช้านี้ด้วย ดู [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](dead-letter-topics.md) สำหรับกฎการเก็บรักษาจดหมายและ [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](dead-letter-replay.md) สำหรับการกู้คืนหลังจากแก้ไข Consumer

## วิธีตรวจสอบ

ใช้ [คู่มือปฏิบัติงาน dead-letter](../../observability/runbook.md#kafkadeadletterrecords) เปรียบเทียบความล้มเหลวกับ [การบันทึกเหตุการณ์ด้วย Transactional Outbox](outbox.md) กล่องออกติดตามข้อความที่รอออกจากฐานข้อมูล ความล้มเหลวของตัวรับเกิดขึ้นหลังจากการเผยแพร่

---

ก่อนหน้า · [Problem Details และรหัสคำขอ](problem-details.md) · ถัดไป · [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](caching.md)
