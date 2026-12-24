<#
.SYNOPSIS
    Replaces a key in .env in three steps, so that nobody is signed out and no stored value becomes unreadable.

.DESCRIPTION
    While a key is replaced, instances with the old and the new settings run at the same time. So every instance must
    accept the new key before the first one uses it:

      1. Prepare   makes a new key that is accepted, but not used yet
      2. Switch    uses the new key; the old one is still accepted
      3. Finish    forgets the old key

    After each step, restart with scripts\rolling-update.ps1. For Message, restart the notification service first and
    then the backend. When to go from Switch to Finish:

      Jwt      after 15 minutes, the lifetime of an access token
      Totp     when the metric wallet_encryption_old_values is 0 for all columns (the backend re-encrypts them)
      Pii      the same
      Message  when the outbox is empty and wallet-notification-group has no lag

    Old backups still need the old key. Keep it somewhere safe for as long as you keep them.

.EXAMPLE
    .\scripts\rotate-key.ps1 -Key Jwt -Step Prepare
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][ValidateSet('Jwt', 'Totp', 'Pii', 'Message')][string]$Key,
    [Parameter(Mandatory = $true)][ValidateSet('Prepare', 'Switch', 'Finish')][string]$Step,
    [string]$EnvFile = (Join-Path (Split-Path -Parent $PSScriptRoot) '.env')
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path $EnvFile)) { throw "$EnvFile not found" }
$EnvFile = (Resolve-Path $EnvFile).Path
$lines = [Collections.Generic.List[string]][IO.File]::ReadAllLines($EnvFile)

function Get-Setting([string]$Name) {
    $line = $lines | Where-Object { $_ -match "^$Name=" } | Select-Object -Last 1
    if ($line) { return $line.Substring($Name.Length + 1).Trim().Trim('"', "'") }
    return ''
}

function Set-Setting([string]$Name, [string]$Value) {
    $index = $lines.FindLastIndex([Predicate[string]] { param($line) $line -match "^$Name=" })
    if ($index -ge 0) { $lines[$index] = "$Name=$Value" } else { $lines.Add("$Name=$Value") }
}

function New-Aes256Key {
    $bytes = New-Object byte[] 32
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    return [Convert]::ToBase64String($bytes)
}

# DER: a type byte, the length, the content.
function ConvertTo-Der([byte]$Type, [byte[]]$Content) {
    $length = $Content.Length
    if ($length -lt 128) { $header = @($Type, $length) }
    elseif ($length -lt 256) { $header = @($Type, 0x81, $length) }
    else { $header = @($Type, 0x82, [math]::Floor($length / 256), ($length % 256)) }
    return [byte[]]($header + $Content)
}

# The public half (X.509 form) of an RSA private key (PKCS#8, base64). Windows PowerShell has no command for it.
function Get-PublicKey([string]$PrivateKey) {
    $format = [Security.Cryptography.CngKeyBlobFormat]::Pkcs8PrivateBlob
    $rsa = New-Object Security.Cryptography.RSACng ([Security.Cryptography.CngKey]::Import([Convert]::FromBase64String($PrivateKey), $format))
    $public = $rsa.ExportParameters($false)
    # The leading zero keeps a number whose first bit is set from being read as negative.
    $modulus = ConvertTo-Der 0x02 ([byte[]](@(0) + $public.Modulus))
    $exponent = ConvertTo-Der 0x02 $public.Exponent
    $rsaEncryption = [byte[]](0x30, 0x0D, 0x06, 0x09, 0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x01, 0x01, 0x05, 0x00)
    $bits = ConvertTo-Der 0x03 ([byte[]](@(0) + (ConvertTo-Der 0x30 ([byte[]]($modulus + $exponent)))))
    return [Convert]::ToBase64String((ConvertTo-Der 0x30 ([byte[]]($rsaEncryption + $bits))))
}

$current, $others = @{
    Jwt     = 'JWT_PRIVATE_KEY', 'JWT_OTHER_PUBLIC_KEYS'
    Totp    = 'TOTP_ENCRYPTION_KEY', 'TOTP_OTHER_KEYS'
    Pii     = 'PII_ENCRYPTION_KEY', 'PII_OTHER_KEYS'
    Message = 'MESSAGE_ENCRYPTION_KEY', 'MESSAGE_OTHER_KEYS'
}[$Key]
# The applications do not read this one. It keeps the new private key until the switch.
$nextJwt = 'JWT_NEXT_PRIVATE_KEY'

$old = Get-Setting $current
if (-not $old -and $Key -eq 'Pii') {
    throw 'PII_ENCRYPTION_KEY is not set, so the key comes from TOTP_ENCRYPTION_KEY. Replace that one: -Key Totp.'
}
if (-not $old) { throw "$current is not set in $EnvFile" }

switch ($Step) {
    'Prepare' {
        if (Get-Setting $others) { throw "$others is set: a replacement is under way. Continue with Switch or Finish." }
        if ($Key -eq 'Jwt') {
            # RSACng makes a key that is only in memory; CngKey.Create would leave one in the Windows key store.
            $rsa = New-Object Security.Cryptography.RSACng 2048
            $new = [Convert]::ToBase64String($rsa.Key.Export([Security.Cryptography.CngKeyBlobFormat]::Pkcs8PrivateBlob))
            Set-Setting $nextJwt $new
            Set-Setting $others (Get-PublicKey $new)
        } else {
            Set-Setting $others (New-Aes256Key)
        }
        # Lookup hashes stay with the first key: numbers must still be found, and stay unique.
        if ($Key -eq 'Pii' -or ($Key -eq 'Totp' -and -not (Get-Setting 'PII_ENCRYPTION_KEY'))) {
            if (-not (Get-Setting 'PII_INDEX_KEY')) { Set-Setting 'PII_INDEX_KEY' $old }
        }
        # So does the audit chain. Without its own key it uses one derived from the 2FA key; write that one down.
        if ($Key -eq 'Totp' -and -not (Get-Setting 'AUDIT_CHAIN_KEY')) {
            $hmac = New-Object Security.Cryptography.HMACSHA256 (, [Convert]::FromBase64String($old))
            Set-Setting 'AUDIT_CHAIN_KEY' ([Convert]::ToBase64String($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes('digital-wallet/audit-chain/v1'))))
        }
        $next = 'every instance has restarted'
    }
    'Switch' {
        $other = Get-Setting $others
        if (-not $other) { throw "$others is not set. Start with -Step Prepare." }
        if ($Key -eq 'Jwt') {
            $new = Get-Setting $nextJwt
            if (-not $new) { throw "$nextJwt is not set: the switch was already made. Continue with -Step Finish." }
            Set-Setting $current $new
            Set-Setting $others (Get-PublicKey $old)
            Set-Setting $nextJwt ''
        } else {
            Set-Setting $current $other
            Set-Setting $others $old
        }
        $next = 'the old key is no longer in use (see Get-Help .\scripts\rotate-key.ps1)'
    }
    'Finish' {
        if (-not (Get-Setting $others)) { throw "$others is not set: nothing to finish." }
        if ($Key -eq 'Jwt' -and (Get-Setting $nextJwt)) { throw 'The switch has not been made yet. Continue with -Step Switch.' }
        Set-Setting $others ''
        $next = $null
    }
}

# Written next to the file and then moved, so a crash cannot leave half a file.
[IO.File]::WriteAllLines("$EnvFile.tmp", $lines)
Move-Item -Force "$EnvFile.tmp" $EnvFile
Write-Host "$Key key, step $Step done in $EnvFile." -ForegroundColor Green
$services = if ($Key -eq 'Message') { 'notification', 'backend' } else { , 'backend' }
Write-Host 'Now restart:'
foreach ($service in $services) { Write-Host "  .\scripts\rolling-update.ps1 -Service $service" }
if ($next) {
    $following = @{ Prepare = 'Switch'; Switch = 'Finish' }[$Step]
    Write-Host "Then, when ${next}: .\scripts\rotate-key.ps1 -Key $Key -Step $following"
}
