# Read-only checks. Supply a recent successful transfer trace for end-to-end checks.
param(
    [string]$Grafana = 'http://127.0.0.1:3006',
    [string]$Jaeger = 'http://127.0.0.1:16686',
    [string]$Prometheus = 'http://127.0.0.1:9091',
    [string]$Project = 'digital-wallet',
    [switch]$Monitoring,
    [ValidateRange(1,100)][int]$ExpectedConsumers = 2,
    [ValidatePattern('^[0-9a-f]{32}$')][string]$TransferTrace
)
$ErrorActionPreference = 'Stop'
$user = if ($env:GRAFANA_ADMIN_USER) { $env:GRAFANA_ADMIN_USER } else { 'admin' }
$password = if ($env:GRAFANA_ADMIN_PASSWORD) { $env:GRAFANA_ADMIN_PASSWORD } else { 'admin' }
$auth = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("${user}:$password"))
$headers = @{ Authorization = "Basic $auth" }
function Read-WalletGrafana([string]$Path) {
    Invoke-RestMethod "$Grafana/api/$Path" -Headers $headers -TimeoutSec 15
}
function Read-WalletLogs([string]$Query) {
    $encoded = [uri]::EscapeDataString($Query)
    (Read-WalletGrafana "datasources/proxy/uid/wallet-loki/loki/api/v1/query_range?since=1h&limit=20&query=$encoded").data.result
}
if ((Read-WalletGrafana 'datasources/uid/wallet-loki/health').status -ne 'OK') { throw 'Loki unavailable' }
$targets = (Invoke-RestMethod "$Prometheus/api/v1/targets").data.activeTargets
foreach ($job in 'digital-wallet-loki','digital-wallet-backend','digital-wallet-notification') {
    if (!($targets | Where-Object { $_.labels.job -eq $job -and $_.health -eq 'up' })) { throw "$job down" }
}
if (!(Invoke-RestMethod "$Prometheus/api/v1/alertmanagers").data.activeAlertmanagers) { throw 'No Alertmanager' }
$services = (Read-WalletGrafana 'datasources/proxy/uid/wallet-loki/loki/api/v1/label/service/values').data
foreach ($name in 'backend','notification','frontend','postgres','redis','kafka') {
    if ($name -notin $services) { throw "Missing logs for $name" }
}
$projects = (Read-WalletGrafana 'datasources/proxy/uid/wallet-loki/loki/api/v1/label/project/values').data
if ($projects.Count -ne 1 -or $projects[0] -ne $Project) { throw 'Unexpected project in Loki' }
$panels = (Read-WalletGrafana 'dashboards/uid/digital-wallet-logs').dashboard.panels
if ($panels.Count -ne 12) { throw 'Expected 12 provisioned panels' }
foreach ($panel in $panels) {
    $query = $panel.targets[0].expr -replace '\$(environment|service|level)', '.*' -replace '\$__range','15m'
    $query = $query -replace '\$\{\w+:doublequote\}', '""'
    try { Read-WalletLogs $query | Out-Null } catch { throw "Panel $($panel.title) failed. $_" }
}
if ('digital-wallet-backend' -notin (Invoke-RestMethod "$Jaeger/api/v3/services").services) {
    throw 'No backend spans in Jaeger. Check TRACING_EXPORT_ENABLED and send a request.'
}
$proxy = 'datasources/proxy/uid/wallet-jaeger/api'
if ('digital-wallet-backend' -notin (Read-WalletGrafana "$proxy/services").data) {
    throw 'Grafana cannot search Jaeger services'
}
$toLogs = (Read-WalletGrafana 'datasources/uid/wallet-jaeger').jsonData.tracesToLogsV2
$toTrace = (Read-WalletGrafana 'datasources/uid/wallet-loki').jsonData.derivedFields[0]
if ($toLogs.datasourceUid -ne 'wallet-loki' -or $toTrace.datasourceUid -ne 'wallet-jaeger') {
    throw 'Missing bidirectional datasource links'
}
if ($Monitoring) {
    $rules = (Invoke-RestMethod "$Prometheus/api/v1/rules").data.groups
    foreach ($name in 'postgres','kafka','redis') {
        $job = "wallet-$name"
        if (!($targets | Where-Object { $_.labels.job -eq $job -and $_.health -eq 'up' })) {
            throw "$job scrape failed"
        }
        $group = $rules | Where-Object name -eq $job
        if (!$group -or ($group.rules | Where-Object health -ne 'ok')) { throw "$job rules unavailable" }
        $panels = (Read-WalletGrafana "dashboards/uid/digital-wallet-$name").dashboard.panels
        if (!$panels) { throw "Missing $job dashboard" }
        foreach ($panel in $panels) {
            # The PostgreSQL dashboard has one server at a time; check both.
            $servers = if ($name -eq 'postgres') { 'wallet','notification' } else { '' }
            foreach ($server in $servers) {
                $query = [uri]::EscapeDataString($panel.targets[0].expr.Replace('$server', $server))
                $result = Read-WalletGrafana "datasources/proxy/uid/prometheus/api/v1/query?query=$query"
                if (!$result.data.result) { throw "No samples for $job $server / $($panel.title)" }
                if ($panel.id -eq 1 -and $result.data.result[0].value[1] -ne '1') { throw "$name $server down" }
            }
        }
        Write-Output "$job passed $($panels.Count) queries and $($group.rules.Count) rules."
    }
}
if ($TransferTrace) {
    $traces = (Read-WalletGrafana "$proxy/traces/$TransferTrace").data
    if ($TransferTrace -notin $traces.traceID) { throw 'Grafana could not resolve the trace ID' }
    $query = $toLogs.query.Replace('${__span.traceId}', $TransferTrace)
    $lines = (Read-WalletLogs $query).values | ForEach-Object { $_[1] }
    $sample = $lines | Where-Object { $_ -match $toTrace.matcherRegex } | Select-Object -First 1
    if (!$sample -or [regex]::Match($sample, $toTrace.matcherRegex).Groups[1].Value -ne $TransferTrace) {
        throw 'Trace to logs round trip failed'
    }
    foreach ($message in 'Sending outbox event','Processing transfer notification') {
        if (!($lines -match $message)) { throw "Missing correlated log for $message" }
    }
    $resources = (Invoke-RestMethod "$Jaeger/api/v3/traces/$TransferTrace").result.resourceSpans
    $spans = $resources.scopeSpans.spans
    # One trace, two applications: the request's trace went through the outbox and Kafka.
    foreach ($name in 'digital-wallet-backend','digital-wallet-notification') {
        $values = ($resources.resource.attributes | Where-Object key -eq 'service.name').value.stringValue
        if ($name -notin $values) { throw "No spans of $name in the trace" }
    }
    foreach ($name in 'http post /api/v1/transfers','wallet.db.lock','wallet.db.balance',
            'outbox publish wallet.transfer.completed','wallet.transfer.completed process') {
        if ($name -notin $spans.name) { throw "Missing span $name" }
    }
    if (@($spans | Where-Object name -eq 'wallet.transfer.completed process').Count -lt $ExpectedConsumers) {
        throw "Expected at least $ExpectedConsumers consumer spans"
    }
    foreach ($service in 'frontend','backend','notification') {
        $query = '{service="' + $service + '"} |= "' + $TransferTrace + '"'
        if (!(Read-WalletLogs $query)) { throw "Missing trace in $service logs" }
    }
    Write-Output 'Transfer spans and correlated logs passed.'
}
Write-Output 'Prometheus, Loki, project isolation, dashboard queries and Jaeger passed.'
