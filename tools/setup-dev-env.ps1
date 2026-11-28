<#
.SYNOPSIS
Prepares the dev server and the auto-joining dev client. Run once per clone.

.DESCRIPTION
Both run directories are gitignored, so these two files have to be written rather than committed.
Neither setting is guessable, and without them the harness quietly does not work:

- `run/server.properties` turns RCON on, which is how anything involving the Red Planet gets tested
  (a datapack dimension does not exist on the GameTest server).
- `run-client-autojoin/options.txt` turns the accessibility-onboarding screen off. Minecraft only
  runs `--quickPlayMultiplayer` after every initial screen has been dismissed, so with a fresh
  options.txt the auto-joining client sits on the onboarding screen forever and never connects.

.EXAMPLE
./tools/setup-dev-env.ps1
#>
param(
    [int]$RconPort = 25599,
    [string]$RconPassword = "redplanet"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

# --- Dev server ---
$runDir = Join-Path $root "run"
New-Item -ItemType Directory -Force -Path $runDir | Out-Null
@"
# Written by tools/setup-dev-env.ps1
enable-rcon=true
rcon.port=$RconPort
rcon.password=$RconPassword
rcon.broadcast-to-ops=false
online-mode=false
level-name=world
spawn-protection=0
max-players=4
view-distance=6
simulation-distance=6
sync-chunk-writes=false
motd=Red Planet dev server
"@ | Out-File -FilePath (Join-Path $runDir "server.properties") -Encoding ascii
Write-Host "wrote run/server.properties (RCON on port $RconPort)"

# --- Auto-joining dev client ---
$autoJoinDir = Join-Path $root "run-client-autojoin"
New-Item -ItemType Directory -Force -Path $autoJoinDir | Out-Null
@"
onboardAccessibility:false
pauseOnLostFocus:false
tutorialStep:none
"@ | Out-File -FilePath (Join-Path $autoJoinDir "options.txt") -Encoding ascii
Write-Host "wrote run-client-autojoin/options.txt (onboarding screen off)"

Write-Host ""
Write-Host "Then, in two terminals:"
Write-Host "  ./gradlew runServer"
Write-Host "  ./gradlew runClientAutoJoin"
Write-Host "and drive the server with:"
Write-Host "  ./tools/rcon.ps1 -Commands 'execute as Dev run redplanet sealed'"
