# การย้ายข้อมูลด้วย Java

[English](../../en/concepts/java-migrations.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · โครงสร้างฐานข้อมูลและการย้ายข้อมูล

## ทำไมจึงไม่มีไฟล์ SQL สำหรับ V19 ระหว่าง V18 กับ V20?

การเปลี่ยนแปลง V19 แปลงหมายเลขผู้รับเดิมจากค่าธรรมดาเป็นค่าที่ปลอดภัย การแปลงนี้ต้องการรหัสลับและกฎการค้นหาของแอปพลิเคชัน การย้ายด้วย Java สามารถเรียกโค้ดนั้นได้ ในขณะที่ Flyway ยังคงกำหนดเวลาที่จะรันมัน

```mermaid
flowchart TD
    N0["ค่าผู้รับเดิม"] --> N1["การย้าย Java V19"] --> N2["คำนวณดัชนีการค้นหา"] --> N3["เข้ารหัสค่า"] --> N4["ใช้ข้อจำกัดใหม่"] --> N5["ย้ายโครงสร้างข้อมูล V20"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[EncryptRecipientNumbersMigration.java · L40–58](../../../backend/src/main/java/com/example/wallet/config/EncryptRecipientNumbersMigration.java#L40-L58)

```java
@Override
public MigrationVersion getVersion() {
    return MigrationVersion.fromVersion("19");
}

@Override
public String getDescription() {
    return "encrypt recipient numbers";
}

@Override
public Integer getChecksum() {
    return null;
}

@Override
public boolean canExecuteInTransaction() {
    return true;
}
```

คลาส Java ประกาศเวอร์ชัน 19 และอนุญาตให้ทำงานภายใน transaction การนำไปใช้นี้ไม่ส่งกลับ checksum ผู้ทบทวนควรตรวจสอบซอร์สโค้ดและการทดสอบการอัปเกรดแทนที่จะพึ่งพาการเปรียบเทียบ checksum สำหรับขั้นตอนนี้

[EncryptRecipientNumbersMigration.java · L84–90](../../../backend/src/main/java/com/example/wallet/config/EncryptRecipientNumbersMigration.java#L84-L90)

```java
rewrite(connection, "payment_aliases", "alias_value", "alias_value_index", cipher::index);
rewrite(connection, "saved_recipients", "recipient_value", "recipient_value_index", cipher::index);
rewrite(connection, "payment_aliases", "alias_value", "alias_value", this::encrypt);
rewrite(connection, "saved_recipients", "recipient_value", "recipient_value", this::encrypt);
rewrite(connection, "favorite_transfers", "recipient_value", "recipient_value", this::encrypt);
rewrite(connection, "scheduled_transfers", "recipient_value", "recipient_value", this::encrypt);
rewrite(connection, "transfers", "recipient_value", "recipient_value", this::encrypt);
```

การเขียนใหม่สร้างดัชนีการค้นหาก่อนแทนที่หมายเลขเดิม ลำดับนั้นมีความสำคัญเพราะการค้นหาในภายหลังเริ่มต้นจากหมายเลขของลูกค้า การย้ายเดียวกันครอบคลุมผู้รับที่บันทึกไว้ รายการโปรด ตารางเวลา และการโอนเงินก่อนหน้า

## วิธีตรวจสอบ

อ่าน [การทดสอบการย้าย](../../../backend/src/test/java/com/example/wallet/EncryptRecipientNumbersMigrationTest.java#L34) ตรวจสอบว่าค่าเก่ายังคงค้นหาและถอดรหัสได้ และความเป็นเอกลักษณ์ยังคงอยู่ ดู [การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา](personal-data.md) สำหรับการเขียนแอปพลิเคชันปกติหลังการย้าย

---

ก่อนหน้า · [การจัดเวอร์ชัน Migration ด้วย Flyway](flyway.md) · ถัดไป · [การแยก PostgreSQL Schema ตามโมดูล](schema-ownership.md)
