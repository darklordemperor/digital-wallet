# การจัดเวอร์ชัน Migration ด้วย Flyway

[English](../../en/concepts/flyway.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · โครงสร้างฐานข้อมูลและการย้ายข้อมูล

## ฐานข้อมูลที่สร้างใหม่กับฐานข้อมูลที่อัปเกรดมีโครงสร้างตรงกันได้อย่างไร?

แอปพลิเคชันเก็บประวัติการเปลี่ยนแปลงฐานข้อมูลแบบเรียงลำดับ การติดตั้งใหม่ต้องการลำดับทั้งหมด การติดตั้งที่มีอยู่แล้วใช้ประวัติ Flyway ของมันเพื่อระบุเวอร์ชันที่รอดำเนินการ เบื้องหลังปัจจุบันไปถึง V24 รวมถึงการย้าย Java ที่ V19

```mermaid
flowchart TD
    N0["Spring เริ่มต้น"] --> N1["อ่านการย้ายฐานข้อมูลและประวัติฐานข้อมูล"] --> N2["ตรวจสอบเวอร์ชันที่นำไปใช้แล้ว"] --> N3["นำการเปลี่ยนแปลงที่ยังไม่ได้ทำไปใช้"] --> N4["บันทึกเวอร์ชันที่สำเร็จแล้ว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L19–23](../../../backend/src/main/resources/application.yml#L19-L23)

```yaml
flyway:
  enabled: true
  locations: classpath:db/migration
  # Migrations share the pool, so they get the same timeouts. A long migration should start with
  # SET LOCAL statement_timeout = ... (transaction-scoped, never leaks into pooled connections).
```

Spring เปิดใช้งาน Flyway และชี้ไปที่ไดเรกทอรีการย้าย เบื้องหลังเก็บประวัติไว้ในสาธารณะ บริการแจ้งเตือนมี [การตั้งค่าแยก](../../../notification-service/src/main/resources/application.yml#L16-L17) และประวัติแยกต่างหาก แม้ว่าทั้งสองโครงการจะมี V1

[V22__refresh_token_replacement.sql · L1–4](../../../backend/src/main/resources/db/migration/V22__refresh_token_replacement.sql#L1-L4)

```sql
-- Which token took over when this one was rotated. A page reload can cancel a refresh after the server rotated the
-- token but before the browser stored the new cookie; following this link for a few seconds keeps that user signed in.
-- NULL for tokens ended by sign-out, a password change or theft detection.
ALTER TABLE identity.refresh_tokens ADD COLUMN replaced_by UUID;
```

V22 เพิ่มลิงก์การแทนที่ที่เป็น nullable เพื่อรีเฟรชโทเค็น แถวที่มีอยู่สามารถยังคงไม่มีผู้สืบทอด การเพิ่มเวอร์ชันใหม่รักษาบันทึกว่าฐานข้อมูลเก่าไปถึงสถานะปัจจุบันได้อย่างไร

## วิธีตรวจสอบ

เปรียบเทียบ [โฟลเดอร์ SQL](../../../backend/src/main/resources/db/migration) กับ [การย้ายข้อมูลด้วย Java](java-migrations.md) เพื่อการเปลี่ยนแปลงในอนาคต ให้เพิ่มเวอร์ชันใหม่และตรวจสอบทั้งฐานข้อมูลว่างและการอัปเกรดจากเวอร์ชันเก่า

---

ก่อนหน้า · [การตรวจระบบขณะทำงานด้วย OWASP ZAP](zap-baseline.md) · ถัดไป · [การย้ายข้อมูลด้วย Java](java-migrations.md)
