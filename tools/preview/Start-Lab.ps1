param([string]$Java = 'java', [string]$Lab = (Join-Path $PSScriptRoot 'lab'))
$ErrorActionPreference = 'Stop'
$target = [IO.Path]::GetFullPath($Lab)
if (!(Test-Path -LiteralPath (Join-Path $target 'emy-lab.json'))) { throw 'Run Setup-Lab.ps1 first.' }
$properties = Get-Content -LiteralPath (Join-Path $target 'server.properties')
if ($properties -notcontains 'server-ip=127.0.0.1' -or $properties -notcontains 'server-port=25581') { throw 'This launcher only starts the isolated localhost:25581 lab.' }
Write-Output 'After Done, paste commands from FIRST-RUN.txt. Type stop to shut down safely.'
Push-Location -LiteralPath $target
try { & $Java '-Xms512m' '-Xmx2G' '-jar' 'server.jar' '--nogui'; exit $LASTEXITCODE }
finally { Pop-Location }
