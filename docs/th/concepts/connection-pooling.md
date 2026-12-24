# การใช้ Connection Pool ของ HikariCP

[English](../../en/concepts/connection-pooling.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ทำไมคำขอจึงต้องรอตั้งแต่ยังไม่ได้รัน SQL?

การเปิดการเชื่อมต่อฐานข้อมูลสำหรับแต่ละการดำเนินการมีค่าใช้จ่ายด้านเวลา พูลการเชื่อมต่อเก็บชุดการเชื่อมต่อที่นำกลับมาใช้ใหม่ได้ การดำเนินการยืมหนึ่งตัวและคืนเมื่อการทำงานเสร็จสิ้น ธุรกรรมช้าจะยึดการเชื่อมต่อไว้ขณะที่ผู้เรียกอื่นรอ

```mermaid
flowchart TD
    N0["คำขอขาเข้า"] --> N1["ยืมจากพูล"]
    N1 --> N2["Available"] --> N3["รันธุรกรรม"] --> N4["คืนการเชื่อมต่อ"]
    N1 --> N5["พูลยุ่ง"] --> N6["รอสูงสุดตามขีดจำกัดการได้มา"] --> N7["หมดเวลาหากยังยุ่งอยู่"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L8–15](../../../backend/src/main/resources/application.yml#L8-L15)

```yaml
hikari:
  # Fail fast when the pool is exhausted or Postgres is down (-> 503 SERVICE_UNAVAILABLE), instead of 30 s.
  connection-timeout: ${DB_CONNECTION_TIMEOUT_MS:3000}
  validation-timeout: 1000
  data-source-properties:
    # Client-side guard for a silent network (packets dropped, no RST): without it a query waits forever.
    # Kept above statement_timeout so the server-side timeout (-> DATABASE_BUSY) normally fires first.
    socketTimeout: ${DB_SOCKET_TIMEOUT_SECONDS:35}
```

ส่วนหลังใช้เวลารอ 3 วินาทีเป็นค่าเริ่มต้นสำหรับการเชื่อมต่อ พร้อมเวลาหมดอายุการตรวจสอบ 1 วินาที YAML ของมันไม่ได้ระบุขนาดพูลสูงสุด ตรวจสอบการตั้งค่าที่มีประสิทธิภาพในขณะทำงานก่อนประมาณความจุของส่วนหลัง การตั้งค่า socket ใช้หน่วยวินาที ไม่เหมือนเวลาหมดอายุการรับข้อมูลที่ใช้หน่วยมิลลิวินาที

[application.yml · L9–15](../../../notification-service/src/main/resources/application.yml#L9-L15)

```yaml
hikari:
  maximum-pool-size: 5
  connection-timeout: 3000
  validation-timeout: 1000
  data-source-properties:
    socketTimeout: 35
  connection-init-sql: "SET statement_timeout = '30s'; SET lock_timeout = '5s'"
```

บริการแจ้งเตือนกำหนดขีดจำกัดการเชื่อมต่อแต่ละอินสแตนซ์ไว้ที่ 5 การเชื่อมต่อ ดังนั้น 3 อินสแตนซ์จึงอาจใช้การเชื่อมต่อพูลสูงสุด 15 การเชื่อมต่อไปยังฐานข้อมูลแจ้งเตือน กระบวนการอื่นและการเชื่อมต่อบำรุงรักษาจะมีงบประมาณของตัวเอง

## วิธีตรวจสอบ

ตรวจสอบ [กฎการตรวจสอบ PostgreSQL](../../../infra/prometheus/monitoring/dependencies.rules.yml) และเปรียบเทียบการเชื่อมต่อที่ใช้งานได้กับขีดจำกัดของฐานข้อมูล การเพิ่มจำนวนรีพลิคาของแอปพลิเคชันก็เพิ่มความต้องการการเชื่อมต่อที่เป็นไปได้เช่นกัน

---

ก่อนหน้า · [การใช้ UPSERT กับยอดสรุปรายวัน](upserts.md) · ถัดไป · [Timeout ของฐานข้อมูลและข้อผิดพลาดที่ลองใหม่ได้](database-timeouts.md)
