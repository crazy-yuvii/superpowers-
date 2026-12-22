# Downloads required & recommended dependency JARs for Minecraft 26.3 (Fabric)
# into ./mods-deps/ so you can drop them straight into your server & client mods/ folder.

$ErrorActionPreference = "Stop"
$OutDir = Join-Path $PSScriptRoot "..\mods-deps"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Write-Host "Fetching latest Fabric API for Minecraft 26.3 from Modrinth..." -ForegroundColor Cyan
$fabricApi = Invoke-RestMethod "https://api.modrinth.com/v2/project/fabric-api/version?loaders=[%22fabric%22]&game_versions=[%2226.3%22]"
$fFile = $fabricApi[0].files | Where-Object { $_.primary } | Select-Object -First 1
Invoke-WebRequest -Uri $fFile.url -OutFile (Join-Path $OutDir $fFile.filename)
Write-Host "Downloaded $($fFile.filename)" -ForegroundColor Green

Write-Host "Fetching Player Animation Library for Minecraft 26.3 from Modrinth..." -ForegroundColor Cyan
$pal = Invoke-RestMethod "https://api.modrinth.com/v2/project/player-animation-library/version?loaders=[%22fabric%22]&game_versions=[%2226.3%22]"
$pFile = $pal[0].files | Where-Object { $_.primary } | Select-Object -First 1
Invoke-WebRequest -Uri $pFile.url -OutFile (Join-Path $OutDir $pFile.filename)
Write-Host "Downloaded $($pFile.filename)" -ForegroundColor Green

Write-Host "`nAll dependency JARs saved to: $OutDir" -ForegroundColor Yellow
Write-Host "Copy them + your built superpowers-smp-*.jar into BOTH client and server mods/ folders." -ForegroundColor Yellow
