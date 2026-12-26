<#
.SYNOPSIS
    Runs the whole application on a Kubernetes cluster on this computer (kind).

.DESCRIPTION
      Up       creates the cluster if needed, builds the images, creates the keys once and starts everything.
               Then: http://localhost:8098. Again after a change of the code or of infra/helm: replaces what changed,
               without an outage.
      Cluster  only the cluster and the keys, for scripts/gitops.ps1
      Down     deletes the cluster with all its data

    Needs Docker, kubectl, kind and helm: go install sigs.k8s.io/kind@v0.33.0
                                          go install helm.sh/helm/v4/cmd/helm@v4.3.3

.EXAMPLE
    .\scripts\k8s.ps1
.EXAMPLE
    .\scripts\k8s.ps1 -Set SPRING_PROFILES_ACTIVE=dev
    With the demo users.
.EXAMPLE
    kubectl --context kind-wallet -n wallet get pods -o wide --watch
#>
[CmdletBinding()]
param(
    [ValidateSet('Up', 'Cluster', 'Down')][string]$Action = 'Up',
    # Extra environment variables of the backend, NAME=value. They stay until the next -Set.
    [string[]]$Set
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$node = 'kindest/node:v1.36.4@sha256:099e049362a1526b2db71494e1947aae99bd16290d7c895f2b7ea312e3cbfaed'
$metricsServer = 'https://github.com/kubernetes-sigs/metrics-server/releases/download/v0.9.2/components.yaml'
$images = [ordered]@{ backend = 'backend'; notification = 'notification-service'; frontend = 'frontend' }

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program $($Arguments[0]) failed" }
}

# Always names the cluster, so it never changes another one.
function Invoke-Kubectl([string[]]$Arguments) {
    Invoke-Checked kubectl (@('--context', 'kind-wallet') + $Arguments)
}

function New-Key([int]$Bytes = 32) {
    $value = New-Object byte[] $Bytes
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($value)
    $random.Dispose()
    return [Convert]::ToBase64String($value)
}

if ($Action -eq 'Down') {
    Invoke-Checked kind @('delete', 'cluster', '--name', 'wallet')
    return
}

if (@(kind get clusters) -notcontains 'wallet') {
    Invoke-Checked kind @('create', 'cluster', '--config', 'infra/k8s/kind.yaml', '--image', $node)
}

# The autoscaler and "kubectl top" read the CPU use from it. The nodes of kind have no certificate that it could check.
Invoke-Kubectl @('apply', '-f', $metricsServer)
$arguments = kubectl --context kind-wallet -n kube-system get deployment metrics-server -o 'jsonpath={.spec.template.spec.containers[0].args}'
if ($arguments -notmatch 'insecure') {
    $patch = Join-Path ([IO.Path]::GetTempPath()) "wallet-k8s-$PID.json"
    '[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]' |
        Set-Content -Encoding ascii $patch
    Invoke-Kubectl @('-n', 'kube-system', 'patch', 'deployment', 'metrics-server', '--type=json', "--patch-file=$patch")
    Remove-Item $patch
}

Invoke-Kubectl @('apply', '-f', 'infra/k8s/namespace.yaml')
if (-not (kubectl --context kind-wallet -n wallet get secret wallet-keys --ignore-not-found -o name)) {
    # Only once: with other keys, the stored data could not be read any more. Through a file, because arguments of a
    # program are visible to others.
    $rsa = [Security.Cryptography.RSACng]::new(2048)
    $file = Join-Path ([IO.Path]::GetTempPath()) "wallet-k8s-$PID.env"
    try {
        $jwt = [Convert]::ToBase64String($rsa.Key.Export([Security.Cryptography.CngKeyBlobFormat]::Pkcs8PrivateBlob))
        $lines = @("JWT_PRIVATE_KEY=$jwt")
        foreach ($key in 'TOTP_ENCRYPTION_KEY', 'PII_ENCRYPTION_KEY', 'MESSAGE_ENCRYPTION_KEY', 'PAYMENT_WEBHOOK_SECRET',
            'DB_PASSWORD', 'NOTIFICATION_DB_PASSWORD') {
            $lines += "$key=$(New-Key)"
        }
        [IO.File]::WriteAllLines($file, $lines)
        Invoke-Kubectl @('-n', 'wallet', 'create', 'secret', 'generic', 'wallet-keys', "--from-env-file=$file")
    } finally {
        Remove-Item -Force -ErrorAction SilentlyContinue $file
        $rsa.Dispose()
    }
}
if ($Action -eq 'Cluster') { return }

Write-Host 'Building the images and copying them into the nodes' -ForegroundColor Cyan
foreach ($name in $images.Keys) {
    Invoke-Checked docker @('build', '-q', '-t', "digital-wallet-${name}:local", $images[$name])
}
Invoke-Checked kind (@('load', 'docker-image', '--name', 'wallet') + @($images.Keys | ForEach-Object { "digital-wallet-${_}:local" }))

if ($Set) {
    kubectl --context kind-wallet -n wallet delete configmap backend-extra --ignore-not-found | Out-Null
    Invoke-Kubectl (@('-n', 'wallet', 'create', 'configmap', 'backend-extra') + @($Set | ForEach-Object { "--from-literal=$_" }))
}

$before = kubectl --context kind-wallet -n wallet get deployments -o name
Invoke-Checked helm @('upgrade', '--install', 'wallet', 'infra/helm/wallet', '--kube-context', 'kind-wallet', '-n', 'wallet')
if ($before) {
    # The images always have the same name, so Kubernetes does not see that they changed.
    Invoke-Kubectl @('-n', 'wallet', 'rollout', 'restart', 'deployment', 'backend', 'notification', 'frontend')
}
foreach ($name in 'statefulset/postgres', 'statefulset/notification-postgres', 'statefulset/kafka', 'deployment/redis',
    'deployment/backend', 'deployment/notification', 'deployment/frontend') {
    Invoke-Kubectl @('-n', 'wallet', 'rollout', 'status', $name, '--timeout=300s')
}
Write-Host 'http://localhost:8098' -ForegroundColor Green
