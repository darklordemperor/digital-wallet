# การทดสอบสัญญาเหตุการณ์ Kafka

[English](../../en/concepts/event-contracts.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · สถาปัตยกรรมและสัญญาข้อมูล

## หลังแก้ Backend แล้วบริการแจ้งเตือนยังอ่านข้อความเดิมได้ไหม?

แอปพลิเคชันทั้งสองส่วนแบ่งรูปแบบและตัวอย่างเหตุการณ์แทนการนำเข้าคลาสการนำไปใช้ของกันและกัน การทดสอบครอบคลุม JSON ที่ผู้ผลิตเขียนและฟิลด์ที่ Consumer คาดหวัง

```mermaid
flowchart TD
    N0["เบื้องหลังสร้างการชำระเงิน"] --> N1["โหลด Outbox"] --> N2["ตรวจสอบโครงสร้างข้อมูลร่วมกัน"]
    N3["ตัวอย่างร่วมกัน"] --> N2
    N3 --> N4["การแยกชุดข้อมูลของ Consumer"] --> N5["ตรวจสอบฟิลด์แบบเลือกได้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[KafkaEventContractTest.java · L89–94](../../../backend/src/test/java/com/example/wallet/KafkaEventContractTest.java#L89-L94)

```java
TransferReversal reversal = reverseTransferUseCase.reverse(
        sender.id(), transfer.transferId(), "contract test", "contract-" + UUID.randomUUID(), "req");

assertValid("wallet.transfer.completed", outboxPayload("wallet.transfer.completed", transfer.transferId()));
assertValid("wallet.transfer.reversed", outboxPayload("wallet.transfer.reversed", reversal.id()));
assertValid("wallet.notification.requested", outboxPayload("wallet.notification.requested", recipient.id()));
```

การทดสอบผู้ผลิตตรวจสอบโหลดที่สร้างขึ้นระหว่างการดำเนินการแอปพลิเคชันจริง ยังตรวจสอบ [ตัวอย่างที่ไม่ถูกต้อง](../../../backend/src/test/java/com/example/wallet/KafkaEventContractTest.java#L108-L122) เช่น ค่าเงินที่เปลี่ยนจากสตริงจัดรูปแบบเป็นตัวเลข JSON

[EventContractTest.java · L35–41](../../../notification-service/src/test/java/com/example/notification/adapter/in/kafka/EventContractTest.java#L35-L41)

```java
@Test
void shouldReadTheExamplesAndRelyOnRequiredFieldsOnly() throws Exception {
    // senderName is optional; without it the notification says "Someone".
    assertReadable("wallet.transfer.completed", NotificationConsumers.TransferCompleted.class, "senderName");
    assertReadable("wallet.notification.requested", NotificationConsumers.NotificationRequested.class);
    assertReadable("wallet.email.requested", NotificationConsumers.EmailRequested.class);
}
```

การทดสอบฝั่งผู้รับอ่านตัวอย่างร่วมกันและทดสอบฟิลด์ที่จำเป็น ชื่อผู้ส่งอาจขาดได้ ดังนั้นผู้รับจึงต้องจัดการข้อความเมื่อฟิลด์ที่เลือกไว้ขาดหายไป

## วิธีตรวจสอบ

เปรียบเทียบ [ไฟล์เหตุการณ์](../../events) กับตัวกรองเส้นทางสำหรับ [CI backend](../../../.github/workflows/backend-ci.yml#L7-L17) และ [การแจ้งเตือน CI](../../../.github/workflows/notification-ci.yml#L7-L17) ทั้งคู่ทำงานสำหรับการเปลี่ยนแปลงสัญญาเหตุการณ์ การส่งซ้ำและการประมวลผลซ้ำมีทดสอบแยกกัน

---

ก่อนหน้า · [การตรวจสอบ OpenAPI Snapshot และสัญญา TypeScript](openapi-tests.md) · ถัดไป · [การทดสอบด้วย Angular TestBed และ Vitest](vitest.md)
