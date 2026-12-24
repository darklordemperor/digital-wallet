<#
.SYNOPSIS
    Shows the events that could not be processed, and sends them again after the cause is fixed.

.DESCRIPTION
    After three failed attempts a consumer moves an event to the dead letter topic (<topic>.DLT) and goes on with the
    next one. From there:

      List     shows the waiting events: time, place, event id, consumer group and exception. No contents.
      Replay   sends them to their topic again. Every consumer group gets them; those that had handled an event
               recognise its id and ignore it. If the cause is still there, the event comes back here.
      Skip     marks them as dealt with, without sending them. They stay in the topic until Kafka deletes them.

    Emails are kept for one day only: a code that old is of no use.

.EXAMPLE
    .\scripts\dead-letters.ps1
.EXAMPLE
    .\scripts\dead-letters.ps1 -Action Replay -Topic wallet.transfer.completed
#>
[CmdletBinding()]
param(
    [ValidateSet('List', 'Replay', 'Skip')][string]$Action = 'List',
    # Without .DLT. All topics if omitted.
    [string]$Topic = '',
    [string]$Container = 'digital-wallet-kafka',
    # As seen from inside the container. With docker-compose.kafka-cluster.yml: localhost:29092
    [string]$BootstrapServer = 'localhost:9092'
)

$ErrorActionPreference = 'Stop'
$source = Join-Path (Split-Path -Parent $PSScriptRoot) 'infra\kafka'
$libs = Join-Path ([IO.Path]::GetTempPath()) "wallet-kafka-libs-$PID"
New-Item -ItemType Directory $libs | Out-Null
try {
    # The broker's own client library, so the versions fit. Its image has no compiler, the JDK image does.
    foreach ($jar in (docker exec $Container sh -c 'cd /opt/kafka/libs && ls kafka-clients-*.jar slf4j-api-*.jar lz4-java-*.jar snappy-java-*.jar')) {
        docker cp -q "${Container}:/opt/kafka/libs/$jar" $libs
        if ($LASTEXITCODE -ne 0) { throw "Could not copy $jar" }
    }
    if (-not (Get-ChildItem $libs)) { throw "$Container is not running" }
    docker run --rm --network "container:$Container" -v "${source}:/src:ro" -v "${libs}:/libs:ro" eclipse-temurin:21-jdk `
        java -cp '/libs/*' /src/DeadLetters.java $Action.ToLowerInvariant() $BootstrapServer $Topic
    if ($LASTEXITCODE -ne 0) { throw "$Action failed" }
} finally {
    Remove-Item -Recurse -Force $libs
}
