[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$InstancePath,
    [Parameter(Mandatory)][string]$OutDir
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Get-PhysicalDirectory([string]$Path) {
    $item = Get-Item -LiteralPath $Path
    if (!$item.PSIsContainer) { throw "Expected a directory at $Path" }
    if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) {
        $target = @($item.Target)
        if ($target.Count -ne 1) { throw "Cannot resolve link at $Path" }
        $targetPath = $target[0]
        if (![IO.Path]::IsPathRooted($targetPath)) {
            $targetPath = Join-Path $item.Parent.FullName $targetPath
        }
        return Get-PhysicalDirectory $targetPath
    }
    if ($item.Parent) {
        return Join-Path (Get-PhysicalDirectory $item.Parent.FullName) $item.Name
    }
    return $item.FullName
}

$instance = Get-PhysicalDirectory $InstancePath
$game = Get-PhysicalDirectory (Join-Path $instance 'minecraft')
$outputPath = [IO.Path]::GetFullPath($ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutDir))
$outputParent = $outputPath
while (!(Test-Path -LiteralPath $outputParent)) {
    $outputParent = Split-Path -Parent $outputParent
}
$physicalOutput = (Get-PhysicalDirectory $outputParent) + $outputPath.Substring($outputParent.Length)
foreach ($root in @($instance, $game)) {
    if ($physicalOutput.Equals($root, [StringComparison]::OrdinalIgnoreCase) -or
        $physicalOutput.StartsWith($root.TrimEnd('\') + '\', [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Preflight output must be outside the inspected instance.'
    }
}

$latest = Join-Path $game 'logs/latest.log'
$runtime = @()
if (Test-Path -LiteralPath $latest) {
    $runtime = @(Select-String -LiteralPath $latest -Pattern 'Forge Mod Loader version|\[FML\]: Cleanroom version|Java is OpenJDK|identified \d+ mods to load' |
        ForEach-Object { $_.Line })
}

# Legacy Forge crash tables expose runtime IDs and the archive that supplied each mod.
$crashDir = Join-Path $game 'crash-reports'
$observedMods = @()
$observedFrom = $null
if (Test-Path -LiteralPath $crashDir) {
    foreach ($crash in (Get-ChildItem -LiteralPath $crashDir -File -Filter 'crash-*.txt' |
            Sort-Object LastWriteTime -Descending | Select-Object -First 5)) {
        $rows = @(Select-String -LiteralPath $crash.FullName -Pattern '^\s*\|\s*[A-Z]+\s*\|' |
            ForEach-Object {
                $columns = $_.Line.Split('|').Trim()
                if ($columns.Count -ge 6 -and $columns[2] -and $columns[4] -match '\.jar(?:\.disabled)?$') {
                    [ordered]@{ state = $columns[1]; id = $columns[2]; version = $columns[3]; archive = $columns[4] }
                }
            })
        if ($rows.Count) {
            $observedMods = $rows
            $observedFrom = $crash.Name
            break
        }
    }
}

$jars = @(Get-ChildItem -LiteralPath (Join-Path $game 'mods') -Recurse -File |
    Where-Object { $_.Name -match '\.jar(\.disabled)?$' } | Sort-Object FullName | ForEach-Object {
        $file = $_
        $declared = @()
        $metadataError = $null
        try {
            $archive = [IO.Compression.ZipFile]::OpenRead($file.FullName)
            try {
                $entry = $archive.GetEntry('mcmod.info')
                if ($entry -and $entry.Length -gt 1048576) { throw 'Metadata exceeds 1 MiB.' }
                if ($entry) {
                    $reader = [IO.StreamReader]::new($entry.Open())
                    try { $metadata = ConvertFrom-Json -InputObject $reader.ReadToEnd() }
                    finally { $reader.Dispose() }
                    $rows = if ($metadata.PSObject.Properties['modList']) { $metadata.modList } else { $metadata }
                    $declared = @($rows | Where-Object { $_.modid } | ForEach-Object {
                        [ordered]@{ id = $_.modid; version = $_.version }
                    })
                }
            } finally { $archive.Dispose() }
        } catch {
            $metadataError = $_.Exception.Message
        }
        [ordered]@{
            path = $file.FullName.Substring($game.Length + 1)
            active = $file.Extension -ieq '.jar'
            sha256 = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
            declared = $declared
            metadataError = $metadataError
        }
    })

$duplicates = @($jars | Where-Object { $_.active } | ForEach-Object {
    $path = $_.path
    $_.declared | ForEach-Object { [pscustomobject]@{ id = $_.id; path = $path } }
} | Group-Object id | Where-Object { @($_.Group.path | Sort-Object -Unique).Count -gt 1 } | ForEach-Object {
    [ordered]@{ id = $_.Name; paths = @($_.Group.path | Sort-Object -Unique) }
})

$config = @(Get-ChildItem -LiteralPath (Join-Path $game 'config') -Recurse -File |
    Sort-Object FullName | ForEach-Object {
        [ordered]@{
            path = $_.FullName.Substring($game.Length + 1)
            sha256 = (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash
        }
    })
$pack = Get-Content -LiteralPath (Join-Path $instance 'mmc-pack.json') -Raw | ConvertFrom-Json
$launcher = @(Select-String -LiteralPath (Join-Path $instance 'instance.cfg') -Pattern '^(JavaPath|JavaVersion|OverrideJava[^=]*|OverrideMemory|MinMemAlloc|MaxMemAlloc)=' |
    ForEach-Object { $_.Line })
$report = [ordered]@{
    instance = $instance
    game = $game
    components = @($pack.components | Select-Object uid, version)
    launcher = $launcher
    launcherConfigSha256 = (Get-FileHash -LiteralPath (Join-Path $instance 'instance.cfg')).Hash
    runtime = $runtime
    historicalFmlInventorySource = $observedFrom
    historicalFmlMods = $observedMods
    jars = $jars
    duplicateDeclaredIds = $duplicates
    config = $config
}
$null = New-Item -Path $physicalOutput -ItemType Directory -Force
$report | ConvertTo-Json -Depth 12 | Set-Content -LiteralPath (Join-Path $physicalOutput 'inventory.json') -Encoding UTF8
$active = @($jars | Where-Object { $_.active }).Count
@(
    '# Military Core V3 instance preflight'
    ''
    "Resolved instance: $instance"
    "Game directory: $game"
    "Active JAR files: $active"
    "Disabled JAR files: $($jars.Count - $active)"
    "Duplicate IDs declared by separate active archives: $($duplicates.Count)"
    "Hashed config files: $($config.Count)"
    ''
    'Declared archive IDs, observed runtime counts, and any historical FML archive mapping are recorded separately in inventory.json.'
    ''
    $runtime
) | Set-Content -LiteralPath (Join-Path $physicalOutput 'inventory.md') -Encoding UTF8
Write-Output "Military V3 preflight inventory at $physicalOutput"
