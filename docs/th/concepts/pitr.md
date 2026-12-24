# การกู้คืนข้อมูลตามจุดเวลา

[English](../../en/concepts/pitr.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การสำรองและกู้คืนข้อมูล

## จะดูสถานะกระเป๋าเงินก่อนแก้ไขผิดพลาดได้ไหม?

สมมติฐานฐานข้อมูลมีรายการโอนเงินแรกเมื่อทำการสำรองข้อมูลพื้นฐาน รายการโอนเงินที่สองถูก commit แล้วตามด้วยการเปลี่ยนแปลงครั้งที่สามที่ไม่ต้องการ เป้าหมายการกู้คืนระหว่างสอง commit สุดท้ายควรสร้างสำเนาที่มีรายการโอนเงินสองรายการ ฐานข้อมูลยังคงทำงานอยู่

```mermaid
flowchart TD
    N0["สำเนาฐานข้อมูลสำรองก่อนหน้า"] --> N1["เล่นซ้ำ WAL ที่เก็บไว้"] --> N2["การโอนย้ายครั้งที่สอง"] --> N3["เวลาเป้าหมาย"] --> N4["ส่งเสริมสำเนาแยก"] --> N5["ยืนยันบัญชีแยกประเภท"]
    N2 --> N6["การเปลี่ยนแปลงครั้งที่สามทีหลังบนแหล่งข้อมูล"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[pitr-restore.ps1 · L62–72](../../../scripts/pitr-restore.ps1#L62-L72)

```powershell
$backups = @(docker run --rm -v "${archive}:/archive:ro" $image ls /archive/base | Where-Object { $_ -match '^\d{8}T\d{6}Z$' } | Sort-Object -Descending)
$stamp = if ($moment) { $moment.ToString('yyyyMMddTHHmmssZ') } else { '99991231T235959Z' }
# The name is the time the backup began. If it had not ended before -At, PostgreSQL refuses below.
$base = $backups | Where-Object { [string]::CompareOrdinal($_, $stamp) -lt 0 } | Select-Object -First 1
if (-not $base) { throw "No base backup before $At. Existing: $($backups -join ', ')" }

$settings = "restore_command = 'cp /archive/wal/%f %p'`nrecovery_target_action = 'promote'`narchive_mode = off`n"
if ($moment) { $settings += "recovery_target_time = '$($moment.ToString('yyyy-MM-dd HH:mm:ss.ffffff'))+00'`n" }
$encoded = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($settings))
$unpack = 'set -e; umask 077; d=/var/lib/postgresql/18/docker; mkdir -p $d; tar -xzf /archive/base/$BASE/base.tar.gz -C $d;' +
    ' echo $SETTINGS | base64 -d >> $d/postgresql.auto.conf; touch $d/recovery.signal; chown -R postgres:postgres /var/lib/postgresql'
```

สคริปต์เลือกฐานข้อมูลที่มีเวลาประทับก่อนช่วงเวลาที่ต้องการ ตั้งค่าการเล่น WAL และเขียนสัญญาณกู้คืนลงในปริมาตรข้อมูลแยกต่างหาก ให้เวลาประทับพร้อมเขตเวลาที่ชัดเจน หากไม่มีเป้าหมายจะเล่นข้อมูลที่จัดเก็บไว้ที่มีอยู่ สคริปต์ขอการสลับ WAL ที่แหล่งข้อมูลเมื่อสามารถเข้าถึงได้

[pitr-restore.ps1 · L94–105](../../../scripts/pitr-restore.ps1#L94-L105)

```powershell
$check = @"
SELECT 'last_transfer', coalesce(max(created_at)::text, 'none') FROM transfer.transfers
UNION ALL SELECT 'transfers', count(*)::text FROM transfer.transfers
UNION ALL SELECT 'balance_mismatches', count(*)::text FROM ledger.wallets w
 WHERE w.balance <> coalesce((SELECT sum(CASE WHEN l.direction = 'CREDIT' THEN l.amount ELSE -l.amount END)
                              FROM ledger.ledger_entries l WHERE l.wallet_id = w.id), 0);
"@
$rows = docker exec $Target psql -U $User -d $Database -At -F '=' -c $check
if ($LASTEXITCODE -ne 0) { throw 'The check could not be run' }
$rows | ForEach-Object { Write-Host "  $_" }
if ($rows -notcontains 'balance_mismatches=0') { throw 'Balances do not match the ledger in the restored copy' }
Write-Host ("Restored into {0} in {1:n0} s. Look into it: docker exec -it {0} psql -U {2} -d {3}" -f $Target, $watch.Elapsed.TotalSeconds, $User, $Database) -ForegroundColor Green
```

เมื่อการกู้คืนเสร็จสิ้น สคริปต์รายงานรายการโอนเงินล่าสุด นับจำนวนรายการโอนเงิน และตรวจสอบยอดเงินในกระเป๋ากับบัญชีแยกประเภท สำเนาแยกจากแอปพลิเคชันที่ทำงานอยู่ การสลับลูกค้าจะเป็นการตัดสินใจปฏิบัติการเพิ่มเติมและอาจทำให้รายการโอนเงินที่ถูกต้องในภายหลังหายไป

## วิธีตรวจสอบ

ดู [การเรียกใช้ PowerShell ที่ผ่านการทดสอบ](../concepts.md#recovery-choices) ยืนยันธุรกรรมที่ทราบก่อนเป้าหมายปรากฏและหนึ่งรายการที่หายไปหลังจากนั้น บำรุงรักษาฐานข้อมูลการแจ้งเตือนและ Kafka แยกกันเพราะการซ้อนทับกระเป๋ากู้คืนทั้งสองไม่ได้

---

ก่อนหน้า · [การสำรองข้อมูลแบบ Physical และอายุการเก็บ](base-backups.md) · ถัดไป · [Standalone Component และการเริ่ม Angular](angular-bootstrap.md)
