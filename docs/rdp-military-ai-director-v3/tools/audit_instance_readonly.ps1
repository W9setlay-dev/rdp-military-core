<# Read-only instance inventory for the LOCAL coding agent.
   This script never installs mods or modifies Minecraft instance files.
   PowerShell 5.1-compatible. Pipe to a file if a permanent report is desired.
#>
param(
    [string]$InstancePath = 'D:\ElyPrismLauncher\instances\RDP-V3-Lab'
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $InstancePath -PathType Container)) {
    throw "Instance folder not found: $InstancePath"
}
$instance = Get-Item -LiteralPath $InstancePath -Force
Write-Output ('Instance=' + $instance.FullName)
Write-Output ('Attributes=' + $instance.Attributes)
Write-Output ('LinkType=' + $instance.LinkType)
Write-Output ('Target=' + ($instance.Target -join ';'))
if ($instance.Attributes.ToString().Contains('ReparsePoint')) {
    Write-Warning 'Instance is a junction/symlink: verify its PHYSICAL TARGET before making a disposable test copy.'
}
$game = Join-Path $instance.FullName 'minecraft'
$mods = Join-Path $game 'mods'
if (-not (Test-Path -LiteralPath $mods -PathType Container)) {
    Write-Warning 'minecraft/mods folder not present; inspect launcher layout.'
    exit 0
}
Write-Output '---- JAR inventory (SHA256, path; read-only) ----'
Get-ChildItem -LiteralPath $mods -File -Filter '*.jar' -Recurse -ErrorAction Stop |
    Sort-Object FullName |
    ForEach-Object {
        $sha = (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash
        Write-Output ($sha + '  ' + $_.FullName)
    }
Write-Output '---- Launcher metadata paths ----'
@('instance.cfg','mmc-pack.json','minecraft/options.txt','minecraft/config') |
    ForEach-Object {
        $candidate = Join-Path $instance.FullName $_
        if (Test-Path -LiteralPath $candidate) { Write-Output $candidate }
    }
Write-Output 'Inspection complete. No instance files changed.'
