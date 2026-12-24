# การสำรองข้อมูลแบบ Logical ด้วย pg_dump

[English](../../en/concepts/logical-backups.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การสำรองและกู้คืนข้อมูล

## ในไฟล์สำรองกระเป๋าเงินมีข้อมูลอะไรบ้าง?

สคริปต์สำรองข้อมูลรับฐานข้อมูล PostgreSQL หนึ่งฐานต่อครั้ง ผลิตการสำรองข้อมูลแบบกำหนดเองและไฟล์ checksum บริการ wallet และแจ้งเตือนใช้ฐานข้อมูลต่างกัน ดังนั้นการรักษาสองส่วนจึงต้องการการดำเนินการแยกต่างหากพร้อมเวลา snapshot แยกกัน

```mermaid
flowchart TD
    N0["ฐานข้อมูลกระเป๋าเงิน"] --> N1["การเท Wallet และ checksum"]
    N2["ฐานข้อมูลการแจ้งเตือน"] --> N3["การเท Notification และ checksum"]
    N4["ทั้งสองแอปพลิเคชัน"] --> N5["แผนการกู้คืนคีย์แยกต่างหาก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[backup-db.ps1 · L18–24](../../../scripts/backup-db.ps1#L18-L24)

```powershell
param(
    [ValidateSet('wallet', 'notification')][string]$Service = 'wallet',
    [string]$Container = $(if ($Service -eq 'wallet') { 'digital-wallet-postgres' } else { 'digital-wallet-notification-postgres' }),
    [string]$Database = $Service,
    [string]$User = $Service,
    [string]$OutDir = (Join-Path (Split-Path -Parent $PSScriptRoot) 'backups')
)
```

ตัวเลือกบริการเลือก container ฐานข้อมูลและผู้ใช้ Wallet เป็นค่าเริ่มต้น การเลือกแจ้งเตือนชี้ไปที่ฐานข้อมูลอื่น โฟลเดอร์ผลลัพธ์มีค่าเริ่มต้นที่ backups ภายใต้ root ของ repository

[backup-db.ps1 · L33–41](../../../scripts/backup-db.ps1#L33-L41)

```powershell
docker exec $Container pg_dump -Fc --no-owner -U $User -d $Database -f $inContainer
if ($LASTEXITCODE -ne 0) { throw "pg_dump failed (exit $LASTEXITCODE)" }
docker cp "${Container}:$inContainer" $target
if ($LASTEXITCODE -ne 0) { throw "docker cp failed (exit $LASTEXITCODE)" }
docker exec $Container rm -f $inContainer | Out-Null

$hash = (Get-FileHash -Algorithm SHA256 $target).Hash.ToLowerInvariant()
Set-Content -Encoding ascii -Path "$target.sha256" -Value "$hash  $name"
$sizeKb = [math]::Round((Get-Item $target).Length / 1KB, 1)
```

สคริปต์รัน pg_dump ภายใน PostgreSQL คัดลอกผลลัพธ์ออกและคำนวณ checksum SHA-256 บนโฮสต์ Checksum สามารถเปิดเผยการเปลี่ยนแปลงของไฟล์ได้ แต่ไม่แสดงว่าฐานข้อมูลจะกู้คืนหรือว่าค่าที่เข้ารหัสยังคงอ่านได้

## วิธีตรวจสอบ

จาก root ของ repository `.\scripts\backup-db.ps1` และ `.\scripts\backup-db.ps1 -Service notification` สร้างไฟล์แยกกันเมื่อฐานข้อมูลทำงานอยู่ รักษาการเข้าถึงคีย์การเข้ารหัสที่สอดคล้องกันแยกต่างหากและตรวจสอบ [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](restore-validation.md)

---

ก่อนหน้า · [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](event-retention.md) · ถัดไป · [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](restore-validation.md)
