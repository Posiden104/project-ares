<#
.SYNOPSIS
A server console you can type into, for when `./gradlew runServer` does not pass keystrokes through.

.DESCRIPTION
Gradle's run task does not reliably forward the terminal's input to the server process, so typing
in that window may do nothing. This talks to the server over RCON instead, which works from any
terminal, as long as runServer is up. Type a command without the leading slash; "exit" leaves.

.EXAMPLE
./tools/console.ps1
> execute in redplanet:the_red_planet run tp Dev 50 64 46
#>
param(
    [int]$Port = 25599,
    [string]$Password = "redplanet"
)

$ErrorActionPreference = "Stop"
$rcon = Join-Path $PSScriptRoot "rcon.ps1"

Write-Host "Connected to RCON on port $Port. Type a server command (no slash), or 'exit'."
while ($true) {
    $line = Read-Host "server"
    if ($null -eq $line) { break }
    $line = $line.Trim()
    if ($line -eq "") { continue }
    if ($line -in @("exit", "quit")) { break }
    try {
        & $rcon -ServerHost "127.0.0.1" -Port $Port -Password $Password -Commands @($line)
    }
    catch {
        Write-Host "RCON failed: $($_.Exception.Message). Is runServer running?" -ForegroundColor Red
    }
}
