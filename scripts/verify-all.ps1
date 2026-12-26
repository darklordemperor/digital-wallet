<#
.SYNOPSIS
    Runs the same quality gates as the GitHub workflows, locally, without pushing.

.DESCRIPTION
    Mirrors .github/workflows/backend-ci.yml, frontend-ci.yml and e2e.yml (plus infra config checks):
      1. Infra       docker compose up postgres/kafka/redis (--wait), compose config, promtool check
      2. Backend     mvnw spotless:check checkstyle:check verify   (-Fix runs spotless:apply first)
                     + PIT mutation testing (-SkipMutation to skip)
      3. Frontend    npm run lint, format:check, api:check, test --watch=false, build
      4. E2E         docker compose --profile app up --build --wait, Playwright against :8088
      5. Security    (-Security) actionlint, npm audit, Trivy (repo + images), ZAP baseline on :8088,
                     OWASP Dependency-Check with -DependencyCheck (first NVD download is slow)
    Prints a summary table and exits non-zero if any step fails. Windows PowerShell 5.1 compatible.

    The E2E stack shares the dev Postgres/Kafka containers and volume. It is never torn down with -v,
    so seeded dev data survives; backend/frontend containers are stopped afterwards unless -KeepStack.

.EXAMPLE
    .\scripts\verify-all.ps1
.EXAMPLE
    .\scripts\verify-all.ps1 -SkipE2E -Fix
#>
[CmdletBinding()]
param(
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
)

$ErrorActionPreference = 'Continue'
$repoRoot = Split-Path -Parent $PSScriptRoot
$results = New-Object System.Collections.Generic.List[object]
$prometheusImage = 'prom/prometheus:v3.2.1'
$alertmanagerImage = 'prom/alertmanager:v0.28.1'
$trivyImage = 'aquasec/trivy:0.77.0'
$actionlintImage = 'rhysd/actionlint:1.7.12'
$zapImage = 'zaproxy/zap-stable:2.17.1'

function Invoke-Gate {
    param([string]$Name, [scriptblock]$Body)
    Write-Host ''
    Write-Host "==> $Name" -ForegroundColor Cyan
    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    $ok = $false
    try {
        $ok = [bool](& $Body)
    } catch {
        Write-Host "    $($_.Exception.Message)" -ForegroundColor Red
        $ok = $false
    }
    $watch.Stop()
    $status = if ($ok) { 'PASS' } else { 'FAIL' }
    $results.Add([pscustomobject]@{ Step = $Name; Result = $status; Seconds = [math]::Round($watch.Elapsed.TotalSeconds, 1) })
    $color = if ($ok) { 'Green' } else { 'Red' }
    Write-Host "<== $Name : $status" -ForegroundColor $color
}

# Runs a native command; returns $true when it exits 0. Output streams to the console.
function Invoke-Native {
    param([string]$File, [string[]]$Arguments, [string]$WorkingDirectory = $repoRoot)
    Push-Location $WorkingDirectory
    try {
        & $File @Arguments | Out-Host
        return ($LASTEXITCODE -eq 0)
    } finally {
        Pop-Location
    }
}

function New-RandomBase64([int]$Bytes) {
    $buffer = New-Object byte[] $Bytes
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($buffer)
    return [Convert]::ToBase64String($buffer)
}

function Wait-HttpReady([string]$Url, [int]$TimeoutSeconds = 120) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
            Write-Host "    API reachable (HTTP $($response.StatusCode))"
            return $true
        } catch {
            $code = 0
            if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
            # 4xx means nginx reached the backend; only connection errors and 502/503 mean "not ready yet".
            if ($code -ge 400 -and $code -lt 500) { Write-Host "    API reachable (HTTP $code)"; return $true }
        }
        Start-Sleep -Seconds 2
    }
    Write-Host "    API not reachable at $Url within $TimeoutSeconds s" -ForegroundColor Red
    return $false
}

function Test-PortFree([int]$Port) {
    # A trial TcpListener bind is not reliable here: Docker Desktop's relay lets a second socket bind the same port.
    $listening = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    return -not $listening
}

# Fails on HIGH/CRITICAL findings that have a fix; accepted findings go in .trivyignore (with a reason).
# The repo scan uses --offline-scan: resolving pom parents online gets the IP rate-limited by Maven Central;
# backend jars are covered by the image scan and OWASP Dependency-Check.
$trivyCommon = @('--severity', 'HIGH,CRITICAL', '--ignore-unfixed', '--exit-code', '1', '--no-progress',
    '--ignorefile', '/src/.trivyignore')

# ZAP passive baseline against the running nginx stack. Rules set to FAIL in infra/zap/rules.tsv fail the
# gate (exit 1); plain warnings (exit 2) are reported but pass. Report: C:\tmp\zap\zap-report.html.
function Invoke-ZapBaseline {
    $work = 'C:\tmp\zap'
    New-Item -ItemType Directory -Force $work | Out-Null
    Copy-Item (Join-Path $repoRoot 'infra\zap\rules.tsv') (Join-Path $work 'rules.tsv') -Force
    & docker run --rm -v "${work}:/zap/wrk:rw" $zapImage zap-baseline.py -t 'http://host.docker.internal:8088' `
        -c rules.tsv -r zap-report.html -J zap-report.json -m 2 | Out-Host
    $code = $LASTEXITCODE
    Write-Host "    ZAP exit code $code (0 clean, 2 warnings only, 1 FAIL rule hit)" -ForegroundColor DarkGray
    return ($code -eq 0 -or $code -eq 2)
}

$dockerNeeded = (-not ($SkipInfra -and $SkipBackend -and $SkipE2E)) -or $Security
if ($dockerNeeded) {
    docker info --format '{{.ServerVersion}}' *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Host 'Docker is not running. Start Docker Desktop (Testcontainers and the E2E stack need it).' -ForegroundColor Red
        exit 2
    }
    # Another local stack may already own 6379. Our Redis host port only matters to host-run backends,
    # so pick a free port for this run instead of failing (unless our own container already holds it).
    # Reuse the port our running container actually publishes, otherwise compose recreates it on 6379 and fails.
    # `docker port` prints e.g. "0.0.0.0:6380" (nothing when the container is missing or publishes no port).
    $ownRedisPort = ''
    $published = @(docker port digital-wallet-redis 6379/tcp 2>$null) | Where-Object { $_ -match ':(\d+)$' } | Select-Object -First 1
    if ($published -and $published -match ':(\d+)$') { $ownRedisPort = $Matches[1] }
    if (-not $env:REDIS_HOST_PORT) {
        if ($ownRedisPort) {
            if ($ownRedisPort -ne '6379') { $env:REDIS_HOST_PORT = $ownRedisPort }
        } elseif (-not (Test-PortFree 6379)) {
            foreach ($candidate in 6380..6399) {
                if (Test-PortFree $candidate) { $env:REDIS_HOST_PORT = "$candidate"; break }
            }
        }
        if ($env:REDIS_HOST_PORT) {
            Write-Host "Port 6379 is in use; publishing digital-wallet-redis on $($env:REDIS_HOST_PORT) for this run." -ForegroundColor DarkGray
        }
    }
}

if (-not $SkipInfra) {
    Invoke-Gate 'Infra: compose config' {
        $ok = Invoke-Native docker @('compose', '--profile', 'app', '--profile', 'observability', 'config', '--quiet')
        foreach ($overlay in 'monitoring', 'pitr', 'kafka-cluster', 'backup', 'replica', 'cdc', 'analytics') {
            $ok = (Invoke-Native docker @('compose', '-f', 'docker-compose.yml', '-f', "docker-compose.$overlay.yml",
                    '--profile', 'app', '--profile', 'observability', 'config', '--quiet')) -and $ok
        }
        $ok
    }
    Invoke-Gate 'Infra: Kubernetes manifests' { Invoke-Native kubectl @('kustomize', 'infra/k8s', '-o', (New-TemporaryFile)) }
    Invoke-Gate 'Infra: promtool rules' {
        $mount = (Join-Path $repoRoot 'infra/prometheus') + ':/etc/prometheus'
        $ok = Invoke-Native docker @('run', '--rm', '-v', $mount, '--entrypoint', 'promtool', $prometheusImage,
            'check', 'config', '/etc/prometheus/prometheus.yml')
        foreach ($test in Get-ChildItem (Join-Path $repoRoot 'infra/prometheus/*/*.test.yml')) {
            $ok = (Invoke-Native docker @('run', '--rm', '-v', $mount, '--entrypoint', 'promtool', $prometheusImage,
                    'test', 'rules', "/etc/prometheus/$($test.Directory.Name)/$($test.Name)")) -and $ok
        }
        $ok
    }
    Invoke-Gate 'Infra: alert routing' {
        $mount = (Join-Path $repoRoot 'infra/alertmanager') + ':/etc/alertmanager:ro'
        $amtool = @('run', '--rm', '-v', $mount, '--entrypoint', 'amtool', $alertmanagerImage)
        $config = '/etc/alertmanager/alertmanager.yml'
        (Invoke-Native docker ($amtool + @('check-config', $config))) -and
        (Invoke-Native docker ($amtool + @('config', 'routes', 'test', "--config.file=$config",
            '--verify.receivers=inbox-critical', 'severity=critical'))) -and
        (Invoke-Native docker ($amtool + @('config', 'routes', 'test', "--config.file=$config",
            '--verify.receivers=inbox', 'severity=warning')))
    }
    Invoke-Gate 'Infra: runbook covers every alert' { Invoke-Native node @('scripts/check-runbook.mjs') }
    Invoke-Gate 'Infra: postgres/kafka/redis healthy' {
        Invoke-Native docker @('compose', 'up', '-d', '--wait', '--wait-timeout', '180', 'postgres', 'kafka', 'redis')
    }
}

if (-not $SkipBackend) {
    $backend = Join-Path $repoRoot 'backend'
    # The JDK needs a writable AF_UNIX pipe directory on Windows for the Kafka Testcontainers client.
    $udsDir = 'C:\tmp\jdkuds'
    New-Item -ItemType Directory -Force $udsDir | Out-Null
    $previousToolOptions = $env:JAVA_TOOL_OPTIONS
    $env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$udsDir"
    try {
        if ($Fix) {
            Invoke-Gate 'Backend: spotless:apply' { Invoke-Native '.\mvnw.cmd' @('-q', 'spotless:apply') $backend }
        }
        Invoke-Gate 'Backend: spotless + checkstyle' {
            Invoke-Native '.\mvnw.cmd' @('-q', 'spotless:check', 'checkstyle:check') $backend
        }
        Invoke-Gate 'Backend: verify (tests + ArchUnit + JaCoCo)' {
            Invoke-Native '.\mvnw.cmd' @('verify') $backend
        }
        $notification = Join-Path $repoRoot 'notification-service'
        if ($Fix) {
            Invoke-Gate 'Notification: spotless:apply' { Invoke-Native '.\mvnw.cmd' @('-q', 'spotless:apply') $notification }
        }
        Invoke-Gate 'Notification: verify (style + tests + JaCoCo)' {
            Invoke-Native '.\mvnw.cmd' @('spotless:check', 'checkstyle:check', 'verify') $notification
        }
        if (-not $SkipMutation) {
            # PIT minions talk over a Unix domain socket created in java.io.tmpdir; the default %TEMP% path
            # (8.3 short names) makes the connect fail on Windows, so use a short temp directory.
            $pitTmp = 'C:\tmp\pit'
            New-Item -ItemType Directory -Force $pitTmp | Out-Null
            $previousTemp = $env:TEMP
            $previousTmp = $env:TMP
            $env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$udsDir -Djava.io.tmpdir=$pitTmp"
            $env:TEMP = $pitTmp
            $env:TMP = $pitTmp
            try {
                Invoke-Gate 'Backend: mutation testing (PIT)' {
                    Invoke-Native '.\mvnw.cmd' @('-Pmutation', 'test-compile', 'org.pitest:pitest-maven:mutationCoverage') $backend
                }
            } finally {
                $env:TEMP = $previousTemp
                $env:TMP = $previousTmp
            }
        }
    } finally {
        $env:JAVA_TOOL_OPTIONS = $previousToolOptions
    }
}

$frontend = Join-Path $repoRoot 'frontend'
if (-not $SkipFrontend) {
    if ($CleanInstall) {
        Invoke-Gate 'Frontend: npm ci' { Invoke-Native 'npm.cmd' @('ci') $frontend }
    }
    if ($Fix) {
        Invoke-Gate 'Frontend: prettier --write' { Invoke-Native 'npm.cmd' @('run', 'format') $frontend }
    }
    Invoke-Gate 'Frontend: lint' { Invoke-Native 'npm.cmd' @('run', 'lint') $frontend }
    Invoke-Gate 'Frontend: format:check' { Invoke-Native 'npm.cmd' @('run', 'format:check') $frontend }
    Invoke-Gate 'Frontend: API contract (api:check)' { Invoke-Native 'npm.cmd' @('run', 'api:check') $frontend }
    Invoke-Gate 'Frontend: unit tests' { Invoke-Native 'npm.cmd' @('test', '--', '--watch=false') $frontend }
    Invoke-Gate 'Frontend: build' { Invoke-Native 'npm.cmd' @('run', 'build') $frontend }
}

if (-not $SkipE2E) {
    # Compose reads .env; only fill in ephemeral secrets when neither the environment nor .env provides them.
    $envFile = Join-Path $repoRoot '.env'
    $generated = @()
    if (-not (Test-Path $envFile)) {
        if (-not $env:JWT_PRIVATE_KEY) {
            $env:JWT_PRIVATE_KEY = [Convert]::ToBase64String((New-Object Security.Cryptography.RSACng 2048).Key.Export([Security.Cryptography.CngKeyBlobFormat]::Pkcs8PrivateBlob))
            $generated += 'JWT_PRIVATE_KEY'
        }
        if (-not $env:TOTP_ENCRYPTION_KEY) { $env:TOTP_ENCRYPTION_KEY = New-RandomBase64 32; $generated += 'TOTP_ENCRYPTION_KEY' }
        if (-not $env:MESSAGE_ENCRYPTION_KEY) { $env:MESSAGE_ENCRYPTION_KEY = New-RandomBase64 32; $generated += 'MESSAGE_ENCRYPTION_KEY' }
        if (-not $env:PAYMENT_WEBHOOK_SECRET) { $env:PAYMENT_WEBHOOK_SECRET = New-RandomBase64 48; $generated += 'PAYMENT_WEBHOOK_SECRET' }
    }
    # The suite registers many users from one IP; rate limiting itself is covered by RateLimitIntegrationTest.
    if (-not $env:NOTIFICATION_REPLICAS) { $env:NOTIFICATION_REPLICAS = '2'; $generated += 'NOTIFICATION_REPLICAS' }
    if (-not $env:RATE_LIMIT_AUTH_PER_MINUTE) { $env:RATE_LIMIT_AUTH_PER_MINUTE = '200'; $generated += 'RATE_LIMIT_AUTH_PER_MINUTE' }
    if (-not $env:RATE_LIMIT_REFRESH_PER_MINUTE) { $env:RATE_LIMIT_REFRESH_PER_MINUTE = '600'; $generated += 'RATE_LIMIT_REFRESH_PER_MINUTE' }
    if ($generated.Count -gt 0) {
        Write-Host "Using ephemeral secrets for this run: $($generated -join ', ')" -ForegroundColor DarkGray
    }

    $stackUp = $false
    Invoke-Gate 'E2E: build images + start app stack' {
        $script:stackUp = Invoke-Native docker @('compose', '--profile', 'app', 'up', '-d', '--build', '--wait', '--wait-timeout', '300')
        $script:stackUp
    }
    if ($stackUp) {
        Invoke-Gate 'E2E: API reachable via nginx' { Wait-HttpReady 'http://localhost:8088/api/v1/banks' }
        Invoke-Gate 'E2E: Playwright' {
            $env:PLAYWRIGHT_BASE_URL = 'http://localhost:8088'
            try {
                Invoke-Native 'npx.cmd' @('playwright', 'test') $frontend
            } finally {
                Remove-Item Env:PLAYWRIGHT_BASE_URL -ErrorAction SilentlyContinue
            }
        }
        if ($Security) {
            Invoke-Gate 'Security: ZAP baseline (:8088)' { Invoke-ZapBaseline }
        }
    }
    if (-not $KeepStack) {
        # Stop only the app containers; never `down -v`, which would delete the dev Postgres volume.
        Invoke-Native docker @('compose', '--profile', 'app', 'stop', 'backend', 'notification', 'frontend') | Out-Null
    }
    foreach ($name in $generated) { Remove-Item "Env:$name" -ErrorAction SilentlyContinue }
}

if ($Security) {
    $frontend = Join-Path $repoRoot 'frontend'
    Invoke-Gate 'Security: actionlint (workflows)' {
        Invoke-Native docker @('run', '--rm', '-v', "${repoRoot}:/repo", '-w', '/repo', $actionlintImage, '-color')
    }
    Invoke-Gate 'Security: npm audit (high+)' { Invoke-Native 'npm.cmd' @('audit', '--audit-level=high') $frontend }
    Invoke-Gate 'Security: Trivy repo (deps + secrets)' {
        Invoke-Native docker (@('run', '--rm', '-v', 'digital-wallet-trivy-cache:/root/.cache', '-v', "${repoRoot}:/src:ro",
            $trivyImage, 'fs', '--offline-scan') + $trivyCommon + @('--scanners', 'vuln,secret',
            '--skip-dirs', '/src/frontend/node_modules,/src/backend/target,/src/notification-service/target,/src/frontend/dist,/src/backups', '/src'))
    }
    Invoke-Gate 'Security: Trivy images' {
        $ok = $true
        foreach ($image in @('digital-wallet-backend:latest', 'digital-wallet-notification:latest', 'digital-wallet-frontend:latest')) {
            docker image inspect $image *> $null
            if ($LASTEXITCODE -ne 0) {
                Write-Host "    $image not built (run without -SkipE2E first); skipping" -ForegroundColor Yellow
                continue
            }
            $ok = (Invoke-Native docker (@('run', '--rm', '-v', 'digital-wallet-trivy-cache:/root/.cache',
                '-v', '//var/run/docker.sock:/var/run/docker.sock', '-v', "${repoRoot}:/src:ro", $trivyImage, 'image') + $trivyCommon + @($image))) -and $ok
        }
        $ok
    }
    if ($DependencyCheck) {
        Invoke-Gate 'Security: OWASP Dependency-Check' {
            Invoke-Native '.\mvnw.cmd' @('-B', '-Psecurity', 'verify', '-DskipTests', '-Djacoco.skip=true') (Join-Path $repoRoot 'backend')
        }
        Invoke-Gate 'Security: OWASP Dependency-Check (notification)' {
            Invoke-Native '.\mvnw.cmd' @('-B', '-Psecurity', 'verify', '-DskipTests', '-Djacoco.skip=true') (Join-Path $repoRoot 'notification-service')
        }
    }
}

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
