# การจัดเก็บ Write-Ahead Log

[English](../../en/concepts/wal-archiving.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การสำรองและกู้คืนข้อมูล

## จะกู้ข้อมูลที่เปลี่ยนหลังจากสำรองข้อมูลแล้วได้อย่างไร?

PostgreSQL บันทึกการเปลี่ยนแปลงในบันทึกก่อนเขียนหรือ WAL การกำหนดค่า PITR แบบเลือกจะคัดลอกส่วนบันทึกที่เสร็จสมบูรณ์ไปยังส่วนจัดเก็บ จุดเริ่มต้นแบบฐานข้อมูลกายภาพให้จุดเริ่มต้นและลำดับบันทึกต่อเนื่องอธิบายการเปลี่ยนแปลงทีหลัง

```mermaid
flowchart TD
    N0["ฐานข้อมูลกระเป๋าเงิน"] --> N1["ส่วนแบ่ง WAL"] --> N2["ปริมาตรเก็บถาวร"]
    N3["สำเนาฐานข้อมูลทางกายภาพ"] --> N2
    N2 --> N4["สำเนาการกู้คืน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.pitr.yml · L20–27](../../../docker-compose.pitr.yml#L20-L27)

```yaml
command:
  - postgres
  - -c
  - archive_mode=on
  # Never overwrites a file, and the file has its final name only when it is complete. On an error PostgreSQL keeps
  # the log and tries again, so a full or missing archive fills the disk of the database: see the alert.
  - -c
  - archive_command=test ! -f /archive/wal/%f && cp %p /archive/wal/%f.tmp && sync /archive/wal/%f.tmp && mv /archive/wal/%f.tmp /archive/wal/%f
```

การซ้อนทับเปิดโหมดจัดเก็บ คำสั่งคัดลอกส่วนไปยังชื่อชั่วคราวซิงโครไนซ์การคัดลอกแล้วให้ชื่อสุดท้าย การคัดลอกที่ไม่เสร็จสมบูรณ์ไม่ควรดูเหมือนส่วนที่เสร็จสมบูรณ์

[docker-compose.pitr.yml · L30–33](../../../docker-compose.pitr.yml#L30-L33)

```yaml
  - -c
  - archive_timeout=60s
volumes:
  - pitr_archive:/archive
```

กำหนดเวลาหมดอายุของส่วนเก็บสำรองไว้ที่ 60 วินาที ซึ่งส่งเสริมการสลับส่วนในช่วงกิจกรรมเบาๆ ไม่ใช่ขอบเขตสูงสุดที่รับประกันสำหรับการสูญเสียข้อมูล หากส่วนเก็บสำรองหยุดทำงาน ส่วนที่ขาดหาย หรือโฮสต์สูญหาย จุดที่กู้คืนได้จะเก่ากว่ามาก

## วิธีตรวจสอบ

ตรวจสอบ [การแจ้งเตือนการเก็บถาวร](../../observability/runbook.md#postgresqlarchivingfailed) ภาระงานค้างสามารถกินพื้นที่ดิสก์ฐานข้อมูลได้เช่นกัน ปริมาตรส่วนเก็บสำรองแบ่งปันโฮสต์กับแหล่งที่มา ดังนั้นการตั้งค่านี้จึงไม่ป้องกันความเสียหายของโฮสต์นั้น

---

ก่อนหน้า · [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](restore-validation.md) · ถัดไป · [การสำรองข้อมูลแบบ Physical และอายุการเก็บ](base-backups.md)
