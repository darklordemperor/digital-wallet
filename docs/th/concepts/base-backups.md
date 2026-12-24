# การสำรองข้อมูลแบบ Physical และอายุการเก็บ

[English](../../en/concepts/base-backups.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การสำรองและกู้คืนข้อมูล

## ทำไมการกู้จากข้อมูลสำรองเก่าจึงอาจต้องใช้ไฟล์ Log หลายไฟล์?

สำรองฐานเป็นสำเนาของไฟล์คลัสเตอร์ PostgreSQL ที่ใช้เพื่อเริ่มการเล่นซ้ำ สคริปต์พึ่งพา WAL ที่จัดเก็บไว้สำหรับส่วนที่เหลือ การเก็บรักษาสามสำเนาจะมีประโยชน์ก็ต่อเมื่อแต่ละสำเนาต้องมีบันทึกที่ต้องการ จำนวนค่าเริ่มต้นคือสามสำรอง โดยไม่มีจำนวนวันคงที่ที่นัย

```mermaid
flowchart TD
    N0["ตรวจสอบโหมดเก็บถาวร"] --> N1["สร้างสำเนาฐานแบบบีบอัด"] --> N2["เผยแพร่ไดเรกทอรีที่เสร็จสมบูรณ์"] --> N3["ระบุฐานที่เก่าที่สุดที่ยังคงอยู่"] --> N4["อ่าน WAL ที่จำเป็นครั้งแรก"] --> N5["ทำความสะอาดบันทึกก่อนหน้า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[pitr-backup.ps1 · L21–28](../../../scripts/pitr-backup.ps1#L21-L28)

```powershell
$ErrorActionPreference = 'Stop'
$mode = docker exec $Container psql -U $User -d postgres -Atc 'SHOW archive_mode'
if ($LASTEXITCODE -ne 0) { throw "$Container is not running" }
if ($mode -ne 'on') { throw 'Archiving is off. Start the stack with -f docker-compose.yml -f docker-compose.pitr.yml.' }

$name = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ')
# Written under another name first: a directory with a plain time stamp is always complete.
docker exec --user postgres $Container pg_basebackup -U $User -D "/archive/base/$name.partial" -Ft -z -X none --checkpoint=fast
```

สคริปต์ตรวจสอบโหมดจัดเก็บก่อนเริ่ม สร้างสำรอง tar ที่บีบอัดโดยมี WAL จัดหาแยกต่างหาก ชื่อไดเรกทอรีชั่วคราวแยกสำเนาที่กำลังดำเนินการออกจากผู้สมัครที่เสร็จสิ้นแล้ว [ตัวเลือกการเก็บรักษา](../../../scripts/pitr-backup.ps1#L15-L19) ควบคุมว่าจะเก็บสำเนาที่เสร็จสิ้นกี่สำเนา

[pitr-backup.ps1 · L41–47](../../../scripts/pitr-backup.ps1#L41-L47)

```powershell
$oldest = $backups | Select-Object -First $Keep | Select-Object -Last 1
# The backup's label names the first log file it needs. Everything before that is of no use any more.
$label = docker exec $Container tar -xzOf "/archive/base/$oldest/base.tar.gz" backup_label
$first = [regex]::Match(($label -join "`n"), 'START WAL LOCATION: \S+ \(file ([0-9A-F]{24})\)').Groups[1].Value
if (-not $first) { throw "No start position in the backup $oldest; no log files were removed." }
docker exec --user postgres $Container pg_archivecleanup /archive/wal $first
if ($LASTEXITCODE -ne 0) { throw 'pg_archivecleanup failed' }
```

ป้ายสำรองบันทึกส่วน WAL แรกที่จำเป็นโดยฐานที่เก่าที่สุดที่เก็บไว้ ขั้นตอนนี้ทำความสะอาดใช้ขอบเขตนั้น หากสคริปต์ไม่สามารถกำหนดส่วนได้จะหยุดก่อนตัด WAL ที่จัดเก็บไว้

## วิธีตรวจสอบ

ตรวจสอบทั้งเวลาสำรองและความต่อเนื่องของบันทึกก่อนสัญญาหน้าต่างการกู้คืน สคริปต์ยัง [ลบสำเนาฐานที่เก่ากว่า](../../../scripts/pitr-backup.ps1#L33-L40) ไฟล์ .dump แบบตรรกะไม่สามารถแทนที่ฐานทางกายภาพในเวิร์กโฟลว์นี้

---

ก่อนหน้า · [การจัดเก็บ Write-Ahead Log](wal-archiving.md) · ถัดไป · [การกู้คืนข้อมูลตามจุดเวลา](pitr.md)
