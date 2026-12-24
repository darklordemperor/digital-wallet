# การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง

[English](../../en/concepts/restore-validation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การสำรองและกู้คืนข้อมูล

## จะตรวจว่าไฟล์จาก pg_dump ใช้งานได้จริงอย่างไร?

การกู้คืนสำเนาทำให้ผู้ปฏิบัติงานตรวจสอบข้อมูลที่กู้คืนก่อนพิจารณาการเปลี่ยนแปลงใดๆ ในชีวิตจริง สคริปต์สร้างฐานข้อมูลเป้าหมายที่เลือกใหม่ ชื่อ Scratch ตามค่าเริ่มต้นคือ wallet_restore_check และ notification_restore_check เนื้อหาที่มีอยู่ในเป้าหมายนั้นถูกแทนที่

```mermaid
flowchart TD
    N0["ไฟล์เท"] --> N1["ตรวจสอบ sidecar เมื่อมีอยู่"] --> N2["สร้างฐานข้อมูล scratch ใหม่"] --> N3["นำกลับมาใช้ใหม่เนื้อหา"]
    N3 --> N4["ตรวจสอบประวัติการย้าย"]
    N3 --> N5["ตรวจสอบยอดเงินในกระเป๋าเงินเทียบกับบัญชีแยกประเภท"]
    N3 --> N6["ตรวจสอบจำนวนแถว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[restore-db.ps1 · L40–48](../../../scripts/restore-db.ps1#L40-L48)

```powershell
$shaFile = "$File.sha256"
if (Test-Path $shaFile) {
    $expected = ((Get-Content $shaFile -TotalCount 1) -split '\s+')[0]
    $actual = (Get-FileHash -Algorithm SHA256 $File).Hash.ToLowerInvariant()
    if ($expected -ne $actual) { throw "Checksum mismatch for $File (expected $expected, got $actual)" }
    Write-Host 'Checksum OK' -ForegroundColor Green
} else {
    Write-Warning "No $shaFile found; skipping checksum verification."
}
```

หากมี sidecar อยู่ การไม่ตรงกันจะหยุดการกู้คืน Sidecar ที่หายไปจะสร้างคำเตือนและข้ามการตรวจสอบ checksum การตรวจสอบ checksum ที่สำเร็จเพียงยืนยันข้อตกลงกับไฟล์ checksum ที่ให้มา

[restore-db.ps1 · L62–79](../../../scripts/restore-db.ps1#L62-L79)

```powershell
$checkSql = @"
SELECT 'balance_mismatches', count(*) FROM wallets w
 WHERE w.balance <> COALESCE((SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amount ELSE -l.amount END)
                              FROM ledger_entries l WHERE l.wallet_id = w.id), 0)
UNION ALL SELECT 'failed_migrations', count(*) FROM flyway_schema_history WHERE NOT success
UNION ALL SELECT 'users', count(*) FROM users
UNION ALL SELECT 'wallets', count(*) FROM wallets
UNION ALL SELECT 'ledger_entries', count(*) FROM ledger_entries
UNION ALL SELECT 'transfers', count(*) FROM transfers
UNION ALL SELECT 'topups', count(*) FROM topups;
"@
if ($Service -eq 'notification') {
    $checkSql = @"
SELECT 'failed_migrations', count(*) FROM notification.flyway_schema_history WHERE NOT success
UNION ALL SELECT 'notifications', count(*) FROM notification.notifications
UNION ALL SELECT 'mock_emails', count(*) FROM notification.mock_emails
UNION ALL SELECT 'processed_events', count(*) FROM notification.processed_events;
"@
```

สำหรับกระเป๋าเงิน สคริปต์คำนวณยอดคงเหลือแต่ละรายการใหม่จากบันทึกบัญชีแยกประเภทที่ลงนามและตรวจสอบการย้ายถิ่นฐานที่ล้มเหลว สำหรับคำเตือนจะตรวจสอบการย้ายถิ่นฐานและนับรายการในกล่องรับจดหมาย อีเมลจำลอง และเหตุการณ์ที่ประมวลผลแล้ว [ขั้นตอนการตรวจสอบ](../../../scripts/restore-db.ps1#L81-L95) ใช้เส้นทางค้นหาที่รองรับการสำรองข้อมูลกระเป๋าเงินรุ่นเก่าด้วย

## วิธีตรวจสอบ

ตรวจสอบ [วัตถุประสงค์ของ guard](../../../scripts/restore-db.ps1#L23-L38) และยืนยันชื่อ Scratch ก่อนรันการกู้คืน สคริปต์ตรวจสอบตัวแปรไม่แปรเปลี่ยนที่เลือก เปรียบเทียบจำนวนกับบันทึกที่คาดหวัง และทดสอบการอ่านที่ขึ้นอยู่กับคีย์สำคัญก่อนพิจารณาสำเนาที่กู้คืนเป็นสิ่งที่ใช้งานได้

---

ก่อนหน้า · [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](logical-backups.md) · ถัดไป · [การจัดเก็บ Write-Ahead Log](wal-archiving.md)
