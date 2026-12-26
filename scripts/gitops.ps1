<#
.SYNOPSIS
    Releases to the cluster of scripts/k8s.ps1 through Git: Argo CD makes the cluster what the repository says.

.DESCRIPTION
      Up        creates the cluster if needed, installs Argo CD and a small Git server, and releases for the first time.
                Then: http://localhost:8098, with the demo users.
      Release   builds the images under a new tag, writes the tag into the deployment repository and pushes. Nothing
                here talks to the application: Argo CD sees the commit and does the rest. -App: only some of the images.
      Rollback  takes the last commit back (git revert) and pushes
      Status    what Git says and what runs

    The deployment repository is in .gitops/ (not part of this repository): the chart, and environments/local.yaml with
    the tags. Change something there, commit it, and run -Action Push to see Argo CD react.

    Needs Docker, kubectl, git, kind and helm, see scripts/k8s.ps1.

.EXAMPLE
    .\scripts\gitops.ps1 -Action Up
.EXAMPLE
    .\scripts\gitops.ps1 -Action Release -App backend
.EXAMPLE
    kubectl --context kind-wallet -n argocd port-forward svc/argocd-server 8099:443
    The page of Argo CD: https://localhost:8099, user admin. The password is in the secret argocd-initial-admin-secret.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Up', 'Release', 'Rollback', 'Push', 'Status')][string]$Action,
    [ValidateSet('backend', 'notification', 'frontend')][string[]]$App = @('backend', 'notification', 'frontend')
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$argoCd = 'https://raw.githubusercontent.com/argoproj/argo-cd/v3.6.7/manifests/install.yaml'
$rollouts = 'https://github.com/argoproj/argo-rollouts/releases/download/v1.11.0/install.yaml'
$traefikObjects = 'https://raw.githubusercontent.com/traefik/traefik/v3.8.3/docs/content/reference/dynamic-configuration/kubernetes-crd-definition-v1.yml'
$folders = @{ backend = 'backend'; notification = 'notification-service'; frontend = 'frontend' }
$repository = Join-Path (Get-Location) '.gitops'
$environment = Join-Path $repository 'environments/local.yaml'

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program $($Arguments[0]) failed" }
}

function Invoke-Kubectl([string[]]$Arguments) {
    Invoke-Checked kubectl (@('--context', 'kind-wallet') + $Arguments)
}

function Invoke-Git([string[]]$Arguments) {
    Invoke-Checked git (@('-C', $repository) + $Arguments)
}

# Through "kubectl exec" instead of an open port. %S is the Git program that has to run on the other side.
function Push-Repository {
    $server = 'ext::kubectl --context kind-wallet -n argocd exec -i git-server-0 -- %S /git/deploy.git'
    Invoke-Git @('-c', 'protocol.ext.allow=always', 'push', '-q', $server, 'main')
    # Argo CD asks Git every three minutes. A real repository calls a webhook instead.
    Invoke-Kubectl @('-n', 'argocd', 'annotate', 'application', 'wallet', 'argocd.argoproj.io/refresh=normal', '--overwrite')
}

function Publish-Release([string[]]$Names) {
    # The commit says what is inside, the time makes the tag unique if there are changes that are not committed.
    $tag = "$(git rev-parse --short HEAD)-$(Get-Date -Format 'yyyyMMdd-HHmmss')"
    foreach ($name in $Names) {
        Write-Host "Building $name $tag" -ForegroundColor Cyan
        Invoke-Checked docker @('build', '-q', '-t', "digital-wallet-${name}:$tag", $folders[$name])
    }
    Invoke-Checked kind (@('load', 'docker-image', '--name', 'wallet') + @($Names | ForEach-Object { "digital-wallet-${_}:$tag" }))

    if (Test-Path "$repository/wallet") { Remove-Item -Recurse -Force "$repository/wallet" }
    Copy-Item -Recurse 'infra/helm/wallet' "$repository/wallet"
    $text = [IO.File]::ReadAllText($environment)
    foreach ($name in $Names) {
        $text = $text -replace "(?m)^(  ${name}: \{tag: )[^}]*\}", "`${1}$tag}"
    }
    [IO.File]::WriteAllText($environment, $text)
    Invoke-Git @('add', '-A')
    Invoke-Git @('commit', '-q', '-m', "Release $($Names -join ', ') $tag")
    Push-Repository
    Write-Host "Pushed $tag. Argo CD does the rest: .\scripts\gitops.ps1 -Action Status" -ForegroundColor Green
}

switch ($Action) {
    'Up' {
        & "$PSScriptRoot/k8s.ps1" -Action Cluster
        Invoke-Checked docker @('build', '-q', '-t', 'digital-wallet-git-server:local', '-f', 'infra/gitops/git-server.Dockerfile', 'infra/gitops')
        Invoke-Checked kind @('load', 'docker-image', '--name', 'wallet', 'digital-wallet-git-server:local')
        foreach ($name in 'argocd', 'argo-rollouts') {
            if (-not (kubectl --context kind-wallet get namespace $name --ignore-not-found -o name)) {
                Invoke-Kubectl @('create', 'namespace', $name)
            }
        }
        Invoke-Kubectl @('-n', 'argo-rollouts', 'apply', '--server-side', '--force-conflicts', '-f', $rollouts) | Out-Null
        Invoke-Kubectl @('apply', '--server-side', '-f', $traefikObjects) | Out-Null
        # On the server: the descriptions are too long for the note that "apply" leaves on each object otherwise.
        Invoke-Kubectl @('-n', 'argocd', 'apply', '--server-side', '--force-conflicts', '-f', $argoCd) | Out-Null
        Invoke-Kubectl @('apply', '-f', 'infra/gitops/git-server.yaml')
        foreach ($name in 'statefulset/git-server', 'deployment/argocd-repo-server', 'statefulset/argocd-application-controller') {
            Invoke-Kubectl @('-n', 'argocd', 'rollout', 'status', $name, '--timeout=300s')
        }
        Invoke-Kubectl @('apply', '-f', 'infra/gitops/application.yaml')
        if (-not (Test-Path "$repository/.git")) {
            Invoke-Checked git @('init', '-q', '-b', 'main', $repository)
            New-Item -ItemType Directory -Force "$repository/environments" | Out-Null
            Copy-Item 'infra/gitops/local.yaml' $environment
        }
        Publish-Release @('backend', 'notification', 'frontend')
    }
    'Release' { Publish-Release $App }
    'Rollback' {
        Invoke-Git @('revert', '--no-edit', 'HEAD')
        Push-Repository
    }
    'Push' { Push-Repository }
    'Status' {
        Invoke-Git @('log', '--oneline', '-5')
        Invoke-Kubectl @('-n', 'argocd', 'get', 'application', 'wallet', '-o',
            'custom-columns=SYNC:.status.sync.status,HEALTH:.status.health.status,COMMIT:.status.sync.revision')
        Invoke-Kubectl @('-n', 'wallet', 'get', 'rollout', 'backend', '-o',
            'custom-columns=BACKEND:.status.phase,STEP:.status.currentStepIndex,NEW_USERS_PERCENT:.status.canary.weights.canary.weight,WHY:.status.message')
        Invoke-Kubectl @('-n', 'wallet', 'get', 'pods', '-o',
            'custom-columns=POD:.metadata.name,IMAGE:.spec.containers[0].image,READY:.status.containerStatuses[0].ready')
    }
}
