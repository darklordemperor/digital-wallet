# การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน

[English](../../en/concepts/at-least-once.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## ทำไมข้อความที่ส่งสำเร็จแล้วจึงอาจถูกส่งซ้ำ?

ลองจินตนาการถึงชุดเหตุการณ์สามเหตุการณ์ Kafka ยืนยันเหตุการณ์แรก เหตุการณ์ที่สองล้มเหลว และเหตุการณ์ที่สามได้รับการยืนยัน ผู้เผยแพร่บันทึกความคืบหน้าผ่านชุดการยืนยันที่ไม่ขาดตอนเพียงชุดแรก เหตุการณ์ที่สามอาจปรากฏอีกครั้ง

```mermaid
flowchart TD
    N0["ส่ง A B และ C"] --> N1["ยืนยัน A"] --> N2["ทำเครื่องหมาย A"]
    N0 --> N3["B ล้มเหลว"] --> N4["ทิ้ง B และ C ไว้รอ"] --> N5["ลองใหม่"]
    N0 --> N6["C อาจอยู่ใน Kafka แล้ว"] --> N7["มีความเป็นไปได้ที่จะซ้ำ"]
    N5 --> N7
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OutboxEventPublisher.java · L75–91](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L75-L91)

```java
long deadline = System.nanoTime() + CONFIRMATION_TIMEOUT.toNanos();
try {
    for (int i = 0; i < confirmations.size(); i++) {
        current = batch.get(i);
        confirmations.get(i).get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        published.add(current.id());
    }
} catch (InterruptedException ex) {
    Thread.currentThread().interrupt();
} catch (ExecutionException | TimeoutException ex) {
    // The rest stays in the outbox for the next run.
    logFailure(current, ex);
}
if (!published.isEmpty()) {
    outboxEventRepository.markPublished(published);
}
return published.size();
```

ผู้เผยแพร่ตรวจสอบ futures ในลำดับชุดเทียบกับกำหนดเวลาส่วนแบ่งร่วมกัน มันสะสม IDs จนกว่าจะมีข้อยกเว้นขัดจังหวะลูป จากนั้นจึงอัปเดต IDs นั้น การล้มเหลวก่อนที่ฐานข้อมูลจะ commit การอัปเดตนั้นอาจทำให้เกิดการซ้ำได้เช่นกัน

[OutboxEventPublisherTest.java · L45–56](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisherTest.java#L45-L56)

```java
void onlyEventsBeforeTheFirstFailureShouldBeMarked() {
    given(outbox.tryBecomePublisher()).willReturn(true);
    given(outbox.claimUnpublishedBatch(OutboxEventPublisher.BATCH_SIZE)).willReturn(events);
    given(kafka.send(anyRecord()))
            .willReturn(
                    CompletableFuture.completedFuture(null),
                    CompletableFuture.failedFuture(new IllegalStateException("broker is down")),
                    CompletableFuture.completedFuture(null));

    assertThat(publisher.publishPendingEvents()).isEqualTo(1);
    verify(outbox).markPublished(ids(1));
}
```

การทดสอบจัดหา futures สามตัวพร้อมความสำเร็จ ความล้มเหลว และความสำเร็จ มันคาดหวัง ID ที่ทำเครื่องหมายหนึ่งตัว future ที่สามสามารถสำเร็จได้แม้ว่าผู้เผยแพร่จะไม่บันทึกว่าสมบูรณ์ในช่วงรันนี้

## วิธีตรวจสอบ

เปรียบเทียบการเรียกทั้งสามกับ [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md) การส่งอาจเกิดขึ้นสองครั้งในขณะที่ยังคงผลของฐานข้อมูลเกิดขึ้นหนึ่งครั้ง การเล่นซ้ำด้วย event ID ใหม่จะลบการป้องกันนั้นออก

---

ก่อนหน้า · [ลำดับเหตุการณ์ข้าม Topic](event-ordering.md) · ถัดไป · [ความสอดคล้องของรายงานเมื่อประมวลผลครบ](eventual-consistency.md)
