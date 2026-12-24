# Callback เมื่อธุรกรรมสิ้นสุด

[English](../../en/concepts/transaction-callbacks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · งานเบื้องหลัง

## Publisher รู้ได้อย่างไรว่าธุรกรรม Commit แล้ว?

ในโหมดผู้เผยแพร่แบบแอปพลิเคชัน การเพิ่มแถว outbox สามารถส่งสัญญาณให้ worker ได้ ที่เวลาเพิ่มแถว ธุรกรรมอาจยัง rollback อยู่ ดังนั้น worker จึงรอสถานะการเสร็จสิ้นก่อนดำเนินการตามสัญญาณนี้

```mermaid
flowchart TD
    N0["เพิ่มแถวกล่องออก"] --> N1["ผู้เผยแพร่แอปพลิเคชัน"] --> N2["ลงทะเบียนการเรียกกลับ"]
    N2 --> N3["Committed"] --> N4["ปลุก worker"]
    N2 --> N5["เลื่อนกลับ"] --> N6["ข้ามการปลุก"]
    N0 --> N7["โหมดตามบันทึก"] --> N8["สัญญาณจากแอปพลิเคชันไม่พบ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcOutboxEventRepository.java · L64–70](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L64-L70)

```java
            .query(this::mapOutboxEvent)
            .single();
    if (!sentFromTheLog) {
        outboxSignal.getObject().eventWritten();
    }
    return event;
}
```

Repository อ่านแถวที่เพิ่มเสร็จแล้ว ในโหมดแอปพลิเคชันจะแก้ไข worker ผ่าน `ObjectProvider` และเรียก `eventWritten` ส่วน [การกำหนดค่าผู้เผยแพร่](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L29-L44) ยังรองรับ cdc ซึ่งแอปพลิเคชันจะข้ามการแจ้งเตือนนี้

[OutboxPump.java · L46–58](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L46-L58)

```java
@Override
public void eventWritten() {
    if (publishAfterCommit && TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    wake();
                }
            }
        });
    }
}
```

เมื่อเปิดใช้งาน shortcut และมีการซิงค์ธุรกรรม Spring จะเก็บ callback สำหรับตอนเสร็จสิ้น มีเพียง `STATUS_COMMITTED` เท่านั้นที่กระตุ้นการตื่นตัว Callback จะจัดคิวงาน ดังนั้นการ commit การชำระเงินจึงไม่ได้หมายความว่า Kafka รับรู้แล้ว

## วิธีตรวจสอบ

เปรียบเทียบกรณี commit และ rollback ใน [`OutboxPumpTest`](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxPumpTest.java) หากปิด shortcut [การตรวจงานตามเวลาและการประสาน Worker](spring-scheduling.md) ก็ยังสามารถค้นหาแถวที่ค้างอยู่ในโหมดผู้เผยแพร่แบบแอปพลิเคชันได้

---

ก่อนหน้า · [กฎ Rollback เมื่อเข้าสู่ระบบไม่สำเร็จ](transaction-rollback.md) · ถัดไป · [การตรวจงานตามเวลาและการประสาน Worker](spring-scheduling.md)
