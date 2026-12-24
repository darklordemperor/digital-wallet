# พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka

[English](../../en/concepts/kafka-partitions.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การดูแล Kafka

## การโอนสองรายการจากกระเป๋าเดียวกันจะมาถึงตามลำดับเสมอไหม?

หัวข้อถูกแบ่งออกเป็นพาร์ติชัน Consumer ทำงานผ่านบันทึกในลำดับพาร์ติชัน คีย์ของผู้เผยแพร่มีอิทธิพลต่อพาร์ติชันที่เลือกสำหรับข้อความ ดังนั้นความหมายของคีย์จึงสำคัญไม่น้อยไปกว่าจำนวนพาร์ติชัน

```mermaid
flowchart TD
    N0["ย้าย T1"] --> N1["คีย์รวม T1"] --> N2["เลือกพาร์ติชันโดยผู้ผลิต"]
    N3["ย้าย T2"] --> N4["คีย์รวม T2"] --> N5["อาจเป็นพาร์ติชันอื่น"]
    N2 --> N6["ผู้ทำงานสำหรับพาร์ติชันนั้น"]
    N5 --> N7["ผู้ทำงานอีกคน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OutboxEventPublisher.java · L94–97](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L94-L97)

```java
private CompletableFuture<?> send(OutboxEvent event) throws Exception {
    ProducerRecord<String, String> record =
            new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
    record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
```

หัวข้อมาจากประเภทเหตุการณ์ ID รวม (aggregate ID) กลายเป็นคีย์ของข้อความ ส่วน ID เหตุการณ์แยกกันเดินทางในหัวเพื่อลดความซ้ำซ้อน [TransferUseCase](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L240) ใช้ ID การโอน (transfer ID) เป็น ID รวม ดังนั้นการชำระเงินสองครั้งจากกระเป๋าเงินเดียวกันจึงสามารถมีคีย์ต่างกัน

[KafkaConfig.java · L59–64](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L59-L64)

```java
private static TopicBuilder topic(String name, int replicas) {
    return TopicBuilder.name(name)
            .partitions(3)
            .replicas(replicas)
            .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(Math.max(1, replicas - 1)));
}
```

ผู้สร้างหัวข้อฝั่งหลังบ้านขอพาร์ติชันสามพาร์ติชัน กลุ่ม Consumer หนึ่งกลุ่มสามารถกระจายพาร์ติชันของหัวข้อที่กำหนดผ่าน Consumer ที่ใช้งานได้สูงสุดสามตัวในเวลาเดียวกัน การทำซ้ำเปลี่ยนจำนวนสำเนา ไม่ใช่จำนวนพาร์ติชันที่เป็นอิสระ

## วิธีตรวจสอบ

เปรียบเทียบ [การใช้ UPSERT กับยอดสรุปรายวัน](upserts.md) กับ [ธุรกรรมในฐานข้อมูล](transactions.md) ที่เชื่อถือได้ การรายงานสามารถประมวลผลการโอนต่างกันพร้อมกันได้ ฐานข้อมูลบัญชี (ledger) ต้องบังคับใช้กฎการใช้จ่ายก่อนที่เหตุการณ์ใดๆ จะถูกส่ง

---

ก่อนหน้า · [Kafka Broker และ KRaft Controller](kafka-kraft.md) · ถัดไป · [การทำสำเนา Kafka และ In-Sync Replicas](kafka-replication.md)
