param(
    [Parameter(Mandatory=$true)][switch]$AcceptEula,
    [string]$ServerJar,
    [string]$Destination = (Join-Path $PSScriptRoot 'lab')
)
$ErrorActionPreference = 'Stop'
if (!$AcceptEula) { throw 'Read https://aka.ms/MinecraftEULA and pass -AcceptEula only if you accept it.' }
$target = [IO.Path]::GetFullPath($Destination)
if (Test-Path -LiteralPath $target) { throw "Destination already exists; nothing was overwritten: $target" }
$artifact = Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'artifacts') -Filter '*MC-1.21.4.jar'
if (@($artifact).Count -ne 1) { throw 'Expected exactly one modern EMY-BED artifact.' }
$manifest = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'manifest.json') -Raw | ConvertFrom-Json
$expected = $manifest.artifacts.($artifact.Name)
if (!$expected -or (Get-FileHash -LiteralPath $artifact.FullName -Algorithm SHA256).Hash.ToLowerInvariant() -ne $expected) { throw 'Plugin checksum mismatch.' }
New-Item -ItemType Directory -Path $target | Out-Null
New-Item -ItemType Directory -Path (Join-Path $target 'plugins') | Out-Null
$server = Join-Path $target 'server.jar'
if ($ServerJar) {
    Copy-Item -LiteralPath $ServerJar -Destination $server
} else {
    Invoke-WebRequest -UseBasicParsing -Uri 'https://api.purpurmc.org/v2/purpur/1.21.4/2416/download' -OutFile $server
}
if ((Get-FileHash -LiteralPath $server -Algorithm SHA256).Hash.ToLowerInvariant() -ne '5d5e7fbac52581f468768260a6ca3fa5879dcb7839ecf2bfbba342a1c639793d') {
    throw 'Expected official Purpur 1.21.4 build 2416. Server was not started.'
}
Copy-Item -LiteralPath $artifact.FullName -Destination (Join-Path $target 'plugins/EMY-BED.jar')
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'server.properties') -Destination (Join-Path $target 'server.properties')
'eula=true' | Set-Content -Encoding ascii -LiteralPath (Join-Path $target 'eula.txt')
@{ schema=1; root=$target; source=$manifest.commit } | ConvertTo-Json | Set-Content -Encoding ascii -LiteralPath (Join-Path $target 'emy-lab.json')
Write-Output "Prepared isolated lab at $target. Start-Lab.ps1 launches it; type stop in the server console to save and stop."
