# การตรวจสอบบนเครื่องด้วย PowerShell

[English](../../en/concepts/local-verification.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · Continuous integration

## จะจำลองขั้นตอน CI ที่ล้มเหลวบนเครื่องก่อน Push ได้อย่างไร?

สคริปต์การตรวจสอบ Windows จัดกลุ่มการตรวจสอบและบันทึกผลลัพธ์ Flags เปลี่ยนว่าเกตใดรวมอยู่ สรุปสีเขียวในท้องถิ่นมีความหมายก็ต่อเมื่อการตรวจสอบที่เกี่ยวข้องทำงานจริง

```mermaid
flowchart TD
    N0["เลือกการตรวจสอบแบบท้องถิ่น"] --> N1["รันขั้นตอนที่เปิดใช้งาน"] --> N2["รวบรวมผลลัพธ์"]
    N2 --> N3["มีข้อผิดพลาด"] --> N4["Exit 1"]
    N2 --> N5["ไม่มีข้อผิดพลาด"] --> N6["ทบทวนขั้นตอนที่ดำเนินการแล้ว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[verify-all.ps1 · L26–41](../../../scripts/verify-all.ps1#L26-L41)

```powershell
[switch]$SkipInfra,
[switch]$SkipBackend,
[switch]$SkipFrontend,
[switch]$SkipE2E,
# Run spotless:apply and prettier --write before checking (modifies files).
[switch]$Fix,
# Leave the containerized backend/frontend running after E2E.
[switch]$KeepStack,
# Install npm dependencies with `npm ci` first (CI does this; slow locally).
[switch]$CleanInstall,
# Skip PIT mutation testing of the backend money / security logic.
[switch]$SkipMutation,
# Run the security scanners (same jobs as .github/workflows/security.yml).
[switch]$Security,
# Also run OWASP Dependency-Check (-Psecurity); set NVD_API_KEY to speed up the NVD download.
[switch]$DependencyCheck
```

สคริปต์เปิดเผย flags ข้ามและรูปแบบแบบเลือกได้ การติดตั้งที่สะอาดและการตรวจสอบความปลอดภัย PIT เป็นส่วนหนึ่งของโฟลว์แบกเว้นแต่จะข้าม Dependency-Check อยู่ในส่วนความปลอดภัยแบบเลือกได้และต้องการ flag เพิ่มเติม

[verify-all.ps1 · L342–355](../../../scripts/verify-all.ps1#L342-L355)

```powershell
Write-Host ''
Write-Host '================ Summary ================' -ForegroundColor Cyan
$results | Format-Table -AutoSize | Out-Host
$failed = @($results | Where-Object { $_.Result -eq 'FAIL' })
if ($failed.Count -gt 0) {
    Write-Host "$($failed.Count) step(s) failed." -ForegroundColor Red
    exit 1
}
if ($results.Count -eq 0) {
    Write-Host 'Nothing was run (all steps skipped).' -ForegroundColor Yellow
    exit 0
}
Write-Host 'All steps passed.' -ForegroundColor Green
exit 0
```

สรุปผลรายการและคืนค่า exit code ที่ไม่ใช่ศูนย์สำหรับความล้มเหลวที่บันทึกไว้ รวมถึงสาขาที่ชัดเจนว่าไม่มีอะไรเกิดขึ้นซึ่งคืนค่าเป็นศูนย์ ให้อ่านชื่อขั้นตอนก่อนรายงานผลลัพธ์ CI ที่เทียบเท่า

## วิธีตรวจสอบ

สำหรับการตรวจสอบเฉพาะส่วน frontend จาก root ของ repository ให้รัน `.\scripts\verify-all.ps1 -SkipInfra -SkipBackend -SkipE2E` เมื่อติดตั้ง dependencies แล้ว ตรวจสอบ [ภาพรวมสคริปต์](../../../scripts/verify-all.ps1#L5-L17) ก่อนรัน full stack เนื่องจากใช้โครงสร้างพื้นฐานการพัฒนาแบบ local ร่วมกัน

---

ก่อนหน้า · [สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ](ci-delivery.md) · ถัดไป · [การทดสอบ Workflow และกฎแจ้งเตือน](monitoring-tests.md)
