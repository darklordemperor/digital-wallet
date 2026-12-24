# ความเข้ากันได้ของ Schema ระหว่างอัปเกรด

[English](../../en/concepts/migration-compatibility.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · โครงสร้างฐานข้อมูลและการย้ายข้อมูล

## แอปเวอร์ชันเก่าและใหม่อ่านข้อมูลชุดเดียวกันได้ไหม?

ระหว่างการอัปเดตแบบหมุนเวียน ทั้งสองเวอร์ชันอาจให้บริการคำขอ ฐานข้อมูลที่รับรูปแบบสองรูปแบบเพียงแก้ปัญหาบางส่วนเท่านั้น ทั้งสองเวอร์ชันของแอปพลิเคชันต้องสามารถอ่านบันทึกที่อีกเวอร์ชันเขียนได้

```mermaid
flowchart TD
    N0["รูปแบบเก่า"] --> N1["ข้อจำกัด V24 ยอมรับทั้งสอง"]
    N2["รูปแบบที่มีคีย์"] --> N1
    N1 --> N3["ตรวจสอบเครื่องอ่านแอปพลิเคชัน"]
    N3 --> N4["เครื่องอ่านเก่าไม่สามารถอ่านรูปแบบใหม่ได้"] --> N5["การอัปเกรดแบบประสานงาน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[V24__encrypted_values_with_key_id.sql · L1–13](../../../backend/src/main/resources/db/migration/V24__encrypted_values_with_key_id.sql#L1-L13)

```sql
-- V24__encrypted_values_with_key_id.sql
-- Encrypted values now name their key: v2:<key id>:<data>. Older ones (v1:<data>) stay valid until the key is replaced.
-- Plain text is still refused.

ALTER TABLE recipient.payment_aliases
    DROP CONSTRAINT payment_aliases_encrypted_check,
    ADD CONSTRAINT payment_aliases_encrypted_check CHECK (alias_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE recipient.saved_recipients
    DROP CONSTRAINT saved_recipients_encrypted_check,
    ADD CONSTRAINT saved_recipients_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE transfer.favorite_transfers
    DROP CONSTRAINT favorite_transfers_encrypted_check,
    ADD CONSTRAINT favorite_transfers_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
```

V24 ขยายการตรวจสอบบนฟิลด์ที่เข้ารหัสเพื่ออนุญาตให้ใช้คำนำหน้า v1 ในตอนก่อนหน้าหรือคำนำหน้า v2 ที่ประกอบด้วย ID ของกุญแจ การตรวจสอบบังคับรูปแบบที่เก็บไว้ ไม่สามารถให้ตัวถอดรหัสใหม่แก่โค้ดแอปพลิเคชันเก่าได้

[EncryptRecipientNumbersMigration.java · L34–38](../../../backend/src/main/java/com/example/wallet/config/EncryptRecipientNumbersMigration.java#L34-L38)

```java
/** The format of that time, without a key id: V19 only allows that one, and V24 allows both. */
private String encrypt(String value) {
    String sealed = cipher.encrypt(value);
    return AesGcm.LEGACY_PREFIX + sealed.substring(sealed.lastIndexOf(':') + 1);
}
```

การย้ายถิ่นฐานที่เก่ากว่าเขียนการแทนที่แบบดั้งเดิมโดยเจตนาเพื่อให้สามารถทำงานในตำแหน่งในประวัติศาสตร์ของมันได้ สิ่งนี้แสดงให้เห็นว่าทำไมความเข้ากันได้จึงขึ้นอยู่กับเวอร์ชันที่แถวถูกผลิตขึ้น

## วิธีตรวจสอบ

การเรียก [หมายเหตุการดำเนินการ](../../../README.th.md#operations) ชี้ให้เห็นการเปลี่ยนผ่าน V24 เป็นข้อยกเว้นจากการอัปเดตแบบหมุนเวียนทั่วไป แยกการอัปเกรดเป็นรูปแบบข้อมูลใหม่จาก [การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย](rolling-updates.md) ในภายหลังของไบนารีที่เข้ากันได้แล้ว

---

ก่อนหน้า · [ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน](database-per-service.md) · ถัดไป · [คีย์หลัก คีย์นอก และข้อกำหนดของตาราง](relational-constraints.md)
