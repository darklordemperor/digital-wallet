# การประสานงานระหว่าง Outbox Publisher

[English](../../en/concepts/publisher-coordination.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การดูแล Kafka

## อะไรป้องกันไม่ให้ Backend หลายตัวเผยแพร่เหตุการณ์ชุดเดียวกันพร้อมกัน?

แต่ละ backend สามารถสังเกตเหตุการณ์ใหม่ได้ ก่อนอ้างสิทธิ์งาน ผู้เผยแพร่พยายามยึด advisory lock ของ PostgreSQL ร่วมกัน ชื่อ lock เป็นชื่องานแทนแถวของกระเป๋าเงิน เฉพาะอินสแตนซ์ที่ยึดได้จึงดำเนินการต่อในธุรกรรมนี้

```mermaid
flowchart TD
    N0["สองอินสแตนซ์ตื่นตัว"] --> N1["พยายามล็อกคำแนะนำธุรกรรม"]
    N1 --> N2["Busy"] --> N3["ส่งกลับโดยไม่ส่ง"]
    N1 --> N4["Acquired"] --> N5["อ้างสิทธิ์ชุดข้อมูล"] --> N6["เผยแพร่และทำเครื่องหมาย"] --> N7["ธุรกรรมสิ้นสุดลง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcOutboxEventRepository.java · L72–79](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L72-L79)

```java
@Override
public boolean tryBecomePublisher() {
    return jdbcClient
            .sql("SELECT pg_try_advisory_xact_lock(:key)")
            .param("key", PUBLISHER_LOCK)
            .query(Boolean.class)
            .single();
}
```

คำสั่ง try-lock ส่งคืนค่า Boolean ผู้เผยแพร่คู่แข่งไม่ต้องรอให้เพื่อนร่วมทำงานเสร็จ การล็อกแบบขอบเขตธุรกรรมจะปล่อยเมื่อธุรกรรมสิ้นสุด รวมถึงกรณี rollback

[OutboxEventPublisher.java · L58–65](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L58-L65)

```java
@Transactional
public int publishPendingEvents() {
    if (!outboxEventRepository.tryBecomePublisher()) {
        return BUSY;
    }
    List<OutboxEvent> batch = outboxEventRepository.claimUnpublishedBatch(BATCH_SIZE);
    List<CompletableFuture<?>> confirmations = new ArrayList<>();
    List<UUID> published = new ArrayList<>();
```

ผู้เผยแพร่ตรวจสอบการล็อกก่อนจะจองแถว [ปั๊มกล่องออก](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L47-L63) จะตื่นหลังจากเขียนข้อมูลเสร็จและยังมีการตรวจสอบแบบ polling ดังนั้นการรันครั้งหลังจึงสามารถรับงานได้หลังจากการเริ่มต้นใหม่หรือสัญญาณที่พลาดไป

## วิธีตรวจสอบ

การล็อกนี้ป้องกันผู้เผยแพร่ที่ซ้อนทับกันแต่ไม่สามารถทำให้การยืนยัน Kafka และการ commit ในฐานข้อมูลเป็นอะตอมมิกได้ ความล้มเหลวระหว่างทั้งสองอาจทำให้มีการส่งซ้ำ ดู [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md)

---

ก่อนหน้า · [Offset และการจัดสรรพาร์ทิชันใหม่](kafka-offsets.md) · ถัดไป · [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](event-retention.md)
