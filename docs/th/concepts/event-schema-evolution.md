# การเปลี่ยน Schema ของเหตุการณ์

[English](../../en/concepts/event-schema-evolution.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การออกแบบและส่งเหตุการณ์

## กล่องแจ้งเตือนเวอร์ชันใหม่ยังแสดงรายการโอนรุ่นเก่าได้ไหม?

บันทึกเก่าอาจยังอยู่ใน Kafka เมื่อ Consumer ใหม่เริ่มทำงาน ตัวอย่างการโอนรวมถึงชื่อผู้ส่ง แต่เหตุการณ์ก่อนหน้าอาจขาดสิ่งนี้ไป บริการต้องแสดงข้อความที่เป็นประโยชน์ในทั้งสองกรณี

```mermaid
flowchart TD
    N0["โหลดเก่าที่ไม่มีชื่อ"] --> N1["ข้อความผู้ส่งทั่วไป"]
    N2["โหลดใหม่ที่มีชื่อ"] --> N3["ข้อความผู้ส่งที่มีชื่อ"]
    N1 --> N4["กล่องจดหมายผู้รับ"]
    N3 --> N4
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[wallet.transfer.completed.v1.schema.json · L7–16](../../events/wallet.transfer.completed.v1.schema.json#L7-L16)

```json
"additionalProperties": false,
"required": ["transferId", "fromWalletId", "toWalletId", "fromUserId", "toUserId", "senderEmail", "recipientEmail", "amount", "currency", "occurredAt"],
"properties": {
  "transferId": { "$ref": "#/$defs/uuid" },
  "fromWalletId": { "$ref": "#/$defs/uuid" },
  "toWalletId": { "$ref": "#/$defs/uuid" },
  "fromUserId": { "$ref": "#/$defs/uuid" },
  "toUserId": { "$ref": "#/$defs/uuid" },
  "senderEmail": { "type": "string", "minLength": 3, "maxLength": 254 },
  "senderName": { "description": "Full name for the recipient's notification. Optional: events before the notification service do not have it.", "type": "string", "maxLength": 200 },
```

รายการที่ต้องการละเว้น `senderName` โครงสร้างยังคงกำหนดฟิลด์และปฏิเสธคุณสมบัติที่ไม่ประกาศ ตัวตรวจสอบแบบเข้มงวดที่ใช้โครงสร้างเก่าอาจปฏิเสธฟิลด์ที่เพิ่มใหม่ได้ อัปเดตสัญญาส่วนร่วมและตรวจสอบทั้งผู้อ่านก่อนจะพึ่งพาการเพิ่ม

[NotificationServiceIntegrationTest.java · L116–129](../../../notification-service/src/test/java/com/example/notification/NotificationServiceIntegrationTest.java#L116-L129)

```java
UUID eventId = UUID.randomUUID();
String event = transferCompleted(user, "\"senderName\":\"Alice Sender\",");
send(TRANSFER_COMPLETED, eventId, event);
send(TRANSFER_COMPLETED, eventId, event);
// Same user, so same partition: once this one is there, both copies above were handled.
send(TRANSFER_COMPLETED, UUID.randomUUID(), transferCompleted(user, ""));

waitUntil(() -> count("notifications", user) >= 2);
mockMvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, bearer(user)))
        .andExpect(jsonPath("$", hasSize(2)))
        .andExpect(jsonPath("$[0].body").value("Someone sent you 320.00 THB."))
        .andExpect(jsonPath("$[1].title").value("Money received"))
        .andExpect(jsonPath("$[1].body").value("Alice Sender sent you 320.00 THB."))
        .andExpect(jsonPath("$[1].read").value(false));
```

การทดสอบส่งเหตุการณ์ที่มีชื่อสองครั้งด้วย ID เหตุการณ์เดียวกัน จากนั้นส่งเหตุการณ์ที่แตกต่างโดยไม่มีชื่อ คาดว่าจะมีรายการในกล่องรับสองรายการ รวมถึงข้อความทั่วไปสำหรับรูปร่างที่เก่ากว่า ซึ่งตรวจสอบความเข้ากันได้และการจัดการซ้ำพร้อมกัน

## วิธีตรวจสอบ

เปิด [โหลดตัวอย่าง](../../events/examples/wallet.transfer.completed.v1.json) และเปรียบเทียบกับรายการที่ต้องการ ฐานข้อมูลเรียกใช้เวอร์ชันหัวข้อใหม่เมื่อลบ เปลี่ยนชื่อ หรือเปลี่ยนประเภทของฟิลด์ที่มีอยู่ ดู [การทดสอบสัญญาเหตุการณ์ Kafka](event-contracts.md)

---

ก่อนหน้า · [คีย์ของข้อความ รหัสเหตุการณ์ และ Offset](kafka-event-identity.md) · ถัดไป · [ลำดับเหตุการณ์ข้าม Topic](event-ordering.md)
