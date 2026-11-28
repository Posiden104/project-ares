<#
.SYNOPSIS
Minimal Minecraft RCON client, so the dev server can be driven headlessly.

.DESCRIPTION
This is the project's automated oracle. A datapack dimension does not exist on the GameTest server
(TestServer only builds the overworld), so checks that involve Mars have to run against a real
dedicated server — this is how we talk to one without a game window.

.EXAMPLE
./tools/rcon.ps1 -Commands "execute in redplanet:mars run setblock 0 100 0 minecraft:stone"

.EXAMPLE
./tools/rcon.ps1 -Commands "list","stop"
#>
param(
    [string]$ServerHost = "127.0.0.1",
    [int]$Port = 25599,
    [string]$Password = "redplanet",
    [Parameter(Mandatory = $true)][string[]]$Commands,
    [int]$TimeoutMs = 10000
)

$ErrorActionPreference = "Stop"

# RCON packet types
$TYPE_AUTH = 3
$TYPE_AUTH_RESPONSE = 2
$TYPE_COMMAND = 2

# Every packet must reach the server in ONE socket write.
#
# Minecraft's RconClient does a single read() per packet and then demands that the declared length
# equals exactly (bytesRead - 4), closing the connection otherwise. It also builds a fresh
# BufferedInputStream each iteration, so it cannot reassemble a split packet or handle two packets
# arriving together. Writing field by field through a BinaryWriter on an unbuffered NetworkStream
# sends four bytes first, which the server reads as a 10-bytes-too-short packet and hangs up.
function Write-RconPacket {
    param($Stream, [int]$Id, [int]$Type, [string]$Body)
    $bodyBytes = [System.Text.Encoding]::ASCII.GetBytes($Body)
    $buffer = New-Object System.IO.MemoryStream
    $writer = New-Object System.IO.BinaryWriter($buffer)
    # Length counts id + type + body + two terminating nulls, but not the length field itself.
    $writer.Write([int]($bodyBytes.Length + 10))
    $writer.Write([int]$Id)
    $writer.Write([int]$Type)
    $writer.Write($bodyBytes)
    $writer.Write([byte]0)
    $writer.Write([byte]0)
    $writer.Flush()
    $bytes = $buffer.ToArray()
    $Stream.Write($bytes, 0, $bytes.Length)
    $Stream.Flush()
}

function Read-RconPacket {
    param($Reader)
    $length = $Reader.ReadInt32()
    if ($length -lt 10) { throw "RCON: short packet (length $length)" }
    $id = $Reader.ReadInt32()
    $type = $Reader.ReadInt32()
    $bodyBytes = $Reader.ReadBytes($length - 10)
    # Consume the two trailing nulls.
    $Reader.ReadByte() | Out-Null
    $Reader.ReadByte() | Out-Null
    return [pscustomobject]@{
        Id   = $id
        Type = $type
        Body = [System.Text.Encoding]::UTF8.GetString($bodyBytes)
    }
}

$client = New-Object System.Net.Sockets.TcpClient
try {
    $client.Connect($ServerHost, $Port)
    $client.ReceiveTimeout = $TimeoutMs
    $client.SendTimeout = $TimeoutMs
    # Without this, Nagle can hold a packet back and split it across the server's reads.
    $client.NoDelay = $true
    $stream = $client.GetStream()
    $reader = New-Object System.IO.BinaryReader($stream)

    Write-RconPacket -Stream $stream -Id 1 -Type $TYPE_AUTH -Body $Password
    $auth = Read-RconPacket -Reader $reader
    # A failed login answers with request id -1.
    if ($auth.Id -eq -1) { throw "RCON: authentication failed" }
    if ($auth.Type -ne $TYPE_AUTH_RESPONSE) { throw "RCON: unexpected auth response type $($auth.Type)" }

    $id = 2
    foreach ($command in $Commands) {
        Write-RconPacket -Stream $stream -Id $id -Type $TYPE_COMMAND -Body $command
        $response = Read-RconPacket -Reader $reader
        "--- $command"
        if ($response.Body.Trim().Length -gt 0) { $response.Body.Trim() } else { "(no output)" }
        $id++
    }
}
finally {
    if ($client.Connected) { $client.Close() }
}
