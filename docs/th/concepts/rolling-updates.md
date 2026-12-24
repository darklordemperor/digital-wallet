# การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย

[English](../../en/concepts/rolling-updates.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · Docker และการดูแลระบบขณะทำงาน

## เวอร์ชันใหม่รับงานต่อได้อย่างไรขณะที่ลูกค้ายังเชื่อมต่ออยู่?

สคริปต์อัปเดตท้องถิ่นเริ่มชุดอินสแตนซ์แอปพลิเคชันเพิ่มเติมข้างเคียงกับที่มีอยู่เดิม มันรอให้ชุดใหม่มีสุขภาพดีก่อนจะปลดชุดเก่า ทั้งสองเวอร์ชันแบ่งปันบริการและฐานข้อมูลเดียวกันชั่วคราว

```mermaid
flowchart TD
    N0["ตัวแทนเก่าให้บริการ"] --> N1["เริ่มต้นตัวแทนเพิ่มเติม"] --> N2["ตรวจสอบสุขภาพใหม่"]
    N2 --> N3["Unhealthy"] --> N4["รักษาตัวแทนเก่า"]
    N2 --> N5["Healthy"] --> N6["รอการรีเฟรช DNS"] --> N7["หยุดตัวแทนเก่าตามลำดับ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[rolling-update.ps1 · L51–63](../../../scripts/rolling-update.ps1#L51-L63)

```powershell
Write-Host "Starting $($old.Count) new next to $($old.Count) old $Service instance(s)" -ForegroundColor Cyan
docker @compose up -d --no-deps --no-build --no-recreate --scale "$Service=$($old.Count * 2)" $Service
$started = $LASTEXITCODE -eq 0
$new = @(Get-Instance | Where-Object { $_ -notin $old })

$deadline = (Get-Date).AddSeconds($HealthTimeoutSeconds)
$healthy = $false
while ($started -and -not $healthy -and (Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    $states = @($new | ForEach-Object { docker inspect -f '{{.State.Status}} {{.State.Health.Status}}' $_ })
    if ($states -match '^exited|unhealthy') { break }
    $healthy = $new.Count -eq $old.Count -and @($states -eq 'running healthy').Count -eq $new.Count
}
```

สคริปต์เพิ่มจำนวนอินสแตนซ์ปัจจุบันเป็นสองเท่าโดยไม่ต้องสร้างคอนเทนเนอร์ใหม่ มันระบุ ID ใหม่และตรวจสอบสุขภาพ Docker ของพวกมัน ความล้มเหลวก่อนการส่งช่วงจะทิ้งอินสแตนซ์เก่าไว้ทำงานและกระตุ้น [การทำความสะอาดชุดใหม่](../../../scripts/rolling-update.ps1#L64-L70)

[rolling-update.ps1 · L72–79](../../../scripts/rolling-update.ps1#L72-L79)

```powershell
# nginx asks for the addresses every 5 seconds; let it learn the new ones first.
Start-Sleep -Seconds 7
foreach ($id in $old) {
    Write-Host "Stopping $($id.Substring(0, 12))"
    docker stop --time 40 $id | Out-Null
    docker rm $id | Out-Null
    Start-Sleep -Seconds 6
}
```

สคริปต์รอให้ nginx พบที่อยู่ใหม่ แล้วจึงหยุด instance เดิมทีละตัวโดยกำหนดเวลารอหยุดไว้ 40 วินาที ช่วงที่ทั้งสองรุ่นทำงานพร้อมกันอาจใช้การเชื่อมต่อฐานข้อมูลมากขึ้น

## วิธีตรวจสอบ

ตรวจสอบ [ความเข้ากันได้ของ Schema ระหว่างอัปเกรด](migration-compatibility.md) และ [การใช้ Connection Pool ของ HikariCP](connection-pooling.md) ก่อนตีความการตรวจสอบสุขภาพว่าเป็นหลักฐานของความเข้ากันได้ สคริปต์นี้เป็นเครื่องมือสำหรับดำเนินการแบบเฉพาะที่ แยกจากเวิร์กโฟลว์ GitHub Actions

---

ก่อนหน้า · [การตรวจ Startup, Readiness และ Liveness](health-checks.md) · ถัดไป · [การใช้ nginx เป็น Reverse Proxy](nginx-proxy.md)
