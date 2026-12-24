# Local verification with PowerShell

**English** · [ภาษาไทย](../../th/concepts/local-verification.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Continuous integration

## How can we reproduce an individual CI failure before pushing?

The Windows verification script groups checks and records their results. Flags change which gates are included. A local green summary is meaningful only when the relevant checks actually ran.

```mermaid
flowchart TD
    N0["Select local checks"] --> N1["Run enabled stages"] --> N2["Collect results"]
    N2 --> N3["Failure present"] --> N4["Exit 1"]
    N2 --> N5["No failures"] --> N6["Review executed stages"]
```

## How the wallet implements it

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

The script exposes skip flags as well as optional formatting, clean installation and security checks. PIT belongs to the backend flow unless skipped. Dependency-Check is inside the optional security section and needs its additional flag.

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

The summary lists results and returns a nonzero exit code for recorded failures. It also has an explicit nothing-ran branch that returns zero. Read the stage names before reporting an equivalent CI result.

## What to check

For a frontend-only check from the repository root, run `.\scripts\verify-all.ps1 -SkipInfra -SkipBackend -SkipE2E` with dependencies installed. Review [the script overview](../../../scripts/verify-all.ps1#L5-L17) before running the full stack because it shares local development infrastructure.

---

Previous · [Temporary environments and delivery scope](ci-delivery.md) · Next · [Testing workflows and alert rules](monitoring-tests.md)
