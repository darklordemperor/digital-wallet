<#
.SYNOPSIS
    Starts the local dev stack with demo data in one command (the README Quick Start steps 0-3).

.DESCRIPTION
    1. Checks that Docker is running.
    2. Runs npm install in frontend/ when node_modules is missing.
    3. Starts PostgreSQL, Kafka and Redis with `docker compose up -d --wait`.
    4. Opens one PowerShell window for the backend (`dev` profile, which seeds the demo data)
       and one for the frontend (`npm start`). A service whose port is already in use is
       assumed to be running and is not started again.
    5. Waits for http://localhost:4200 and opens it in the browser (skip with -NoBrowser).

    Stop: Ctrl+C in the two windows, then `docker compose down`.

.EXAMPLE
    .\scripts\start-dev.ps1
.EXAMPLE
    .\scripts\start-dev.ps1 -NoBrowser
#>
[CmdletBinding()]
param(
    # Do not open the browser when the frontend is ready.
    [switch]$NoBrowser,
    # How long to wait for backend (:8080) and frontend (:4200). The first backend build can take minutes.
    [int]$TimeoutSeconds = 300
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $root 'backend'
$frontendDir = Join-Path $root 'frontend'

# Checks IPv4 and IPv6 loopback: `ng serve` listens on ::1 only, Docker and the backend on IPv4.
function Test-PortOpen([int]$Port) {
    foreach ($address in @([System.Net.IPAddress]::Loopback, [System.Net.IPAddress]::IPv6Loopback)) {
        $client = New-Object System.Net.Sockets.TcpClient($address.AddressFamily)
        try {
            $connect = $client.BeginConnect($address, $Port, $null, $null)
            if ($connect.AsyncWaitHandle.WaitOne(300) -and $client.Connected) { return $true }
        } catch {
            # refused or unreachable on this address family: try the next one
        } finally {
            $client.Close()
        }
    }
    return $false
}

function Wait-Port([int]$Port, [string]$Name) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    Write-Host "Waiting for $Name on :$Port (up to $TimeoutSeconds s)..." -NoNewline
    while ((Get-Date) -lt $deadline) {
        if (Test-PortOpen $Port) {
            Write-Host ' ready' -ForegroundColor Green
            return $true
        }
        Write-Host '.' -NoNewline
        Start-Sleep -Seconds 3
    }
    Write-Host ' timed out' -ForegroundColor Yellow
    return $false
}

function Start-DevWindow([string]$Title, [string]$WorkingDirectory, [string]$Command) {
    $script = "`$Host.UI.RawUI.WindowTitle = '$Title'; $Command"
    # -EncodedCommand keeps the quotes intact: with -Command the quotes around "-Dspring-boot.run.profiles=dev"
    # are stripped and PowerShell 5.1 then splits the argument at the dot, so Maven never sees the dev profile.
    $encoded = [Convert]::ToBase64String([System.Text.Encoding]::Unicode.GetBytes($script))
    Start-Process powershell -WorkingDirectory $WorkingDirectory `
        -ArgumentList @('-NoExit', '-NoProfile', '-EncodedCommand', $encoded) | Out-Null
}

# 1. Docker
docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) {
    throw 'Docker is not running. Start Docker Desktop, wait until it is ready, then run this script again.'
}

# 2. Frontend dependencies (one-time)
if (-not (Test-Path (Join-Path $frontendDir 'node_modules'))) {
    Write-Host 'Installing frontend dependencies (npm install)...' -ForegroundColor Cyan
    Push-Location $frontendDir
    try {
        npm.cmd install
        if ($LASTEXITCODE -ne 0) { throw "npm install failed (exit $LASTEXITCODE)" }
    } finally {
        Pop-Location
    }
}

# 3. PostgreSQL, Kafka, Redis
# Another local stack may own 6379 (same rule as verify-all.ps1). Reuse the port our running Redis already
# publishes, otherwise compose recreates it on 6379 and fails; when 6379 is taken, pick a free one.
# The dev backend keeps rate limits in memory, so this host port does not affect it.
if (-not $env:REDIS_HOST_PORT) {
    $ownRedisPort = ''
    # PS 5.1 turns native stderr into an error record under 'Stop'; "no public port" is an expected answer here.
    $ErrorActionPreference = 'Continue'
    $published = @(docker port digital-wallet-redis 6379/tcp 2>$null) |
        Where-Object { $_ -match ':(\d+)$' } | Select-Object -First 1
    $ErrorActionPreference = 'Stop'
    if ($published -and $published -match ':(\d+)$') { $ownRedisPort = $Matches[1] }
    if ($ownRedisPort) {
        if ($ownRedisPort -ne '6379') { $env:REDIS_HOST_PORT = $ownRedisPort }
    } elseif (Test-PortOpen 6379) {
        foreach ($candidate in 6380..6399) {
            if (-not (Test-PortOpen $candidate)) { $env:REDIS_HOST_PORT = "$candidate"; break }
        }
    }
    if ($env:REDIS_HOST_PORT) {
        Write-Host "Port 6379 is in use; publishing digital-wallet-redis on $($env:REDIS_HOST_PORT)." -ForegroundColor DarkGray
    }
}
Write-Host 'Starting PostgreSQL, Kafka and Redis (docker compose up -d --wait)...' -ForegroundColor Cyan
Push-Location $root
try {
    # docker compose writes its progress to stderr; judge it by the exit code only.
    $ErrorActionPreference = 'Continue'
    docker compose up -d --wait
    $composeExit = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($composeExit -ne 0) { throw "docker compose up failed (exit $composeExit)" }
} finally {
    Pop-Location
}

# 4. Backend and frontend, each in its own window
if (Test-PortOpen 8080) {
    Write-Host 'Port 8080 is already in use: assuming the backend is running, not starting another.' -ForegroundColor Yellow
} else {
    Write-Host 'Opening backend window (dev profile, seeds demo data on first run)...' -ForegroundColor Cyan
    # Java on this Windows setup cannot create its AF_UNIX loopback socket in the default temp dir
    # ("Unable to establish loopback connection" from Tomcat and Kafka), so give it a short, writable one.
    $udsDir = 'C:\tmp\jdkuds'
    New-Item -ItemType Directory -Force $udsDir | Out-Null
    Start-DevWindow 'digital-wallet backend :8080' $backendDir `
        ("`$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=$udsDir'; " +
         '.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"')
}

if (Test-PortOpen 4200) {
    Write-Host 'Port 4200 is already in use: assuming the frontend is running, not starting another.' -ForegroundColor Yellow
} else {
    Write-Host 'Opening frontend window (npm start)...' -ForegroundColor Cyan
    Start-DevWindow 'digital-wallet frontend :4200' $frontendDir 'npm.cmd start'
}

# 5. Wait, then open the browser
$backendReady = Wait-Port 8080 'backend'
# After the backend: on a new database its migrations create the schema that this service takes over.
if (Test-PortOpen 8090) {
    Write-Host 'Port 8090 is already in use: assuming the notification service is running.' -ForegroundColor Yellow
} elseif ($backendReady) {
    Start-DevWindow 'digital-wallet notification :8090' (Join-Path $root 'notification-service') `
        ("`$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'; " +
         '.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"')
}
$notificationReady = $backendReady -and (Wait-Port 8090 'notification service')
$frontendReady = Wait-Port 4200 'frontend'

Write-Host ''
Write-Host 'Digital Wallet dev stack' -ForegroundColor Green
Write-Host '  App:        http://localhost:4200'
Write-Host '  Swagger UI: http://localhost:8080/swagger-ui.html'
Write-Host '  Demo login: alice@wallet.demo | bob@wallet.demo | charlie@wallet.demo | admin@wallet.demo'
Write-Host '  Password:   DemoPass123!'
Write-Host '  Stop:       Ctrl+C in the backend, notification and frontend windows, then: docker compose down'

if (-not ($backendReady -and $notificationReady -and $frontendReady)) {
    Write-Host 'Not everything is up yet: check the backend / notification / frontend windows for errors.' -ForegroundColor Yellow
}
if ($frontendReady -and -not $NoBrowser) {
    Start-Process 'http://localhost:4200'
}
