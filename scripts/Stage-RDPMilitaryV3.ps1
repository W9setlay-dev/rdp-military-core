[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$StageInstance,
    [Parameter(Mandatory)][string]$PackageDir,
    [Parameter(Mandatory)][string]$BackupDir,
    [ValidateSet('balanced-post-harvest','hardcore-ongoing-collapse','story','debug-fixture','minimal-safe')]
    [string]$Profile = 'balanced-post-harvest',
    [switch]$PreserveSaves,
    [switch]$Apply,
    [switch]$Rollback
)

$ErrorActionPreference = 'Stop'
if ($Apply -and $Rollback) { throw 'Select apply or rollback.' }

function Assert-OrdinaryPath([string]$Path) {
    $item = Get-Item -LiteralPath $Path
    while ($item) {
        if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) {
            throw "Reparse point is not allowed for a staging write: $($item.FullName)"
        }
        $item = if ($item.PSIsContainer) { $item.Parent } else { $item.Directory }
    }
}

$stage = (Get-Item -LiteralPath $StageInstance).FullName
if ((Split-Path -Leaf $stage) -notmatch '^RDP-V3-Military-Staging(?:-[A-Za-z0-9-]+)?$') {
    throw 'Use a disposable instance named RDP-V3-Military-Staging or RDP-V3-Military-Staging-<suffix>.'
}
$game = Join-Path $stage 'minecraft'
$mods = Join-Path $game 'mods'
Assert-OrdinaryPath $mods
Assert-OrdinaryPath (Join-Path $stage 'instance.cfg')
if (Get-ChildItem -LiteralPath $stage -Recurse -Attributes ReparsePoint | Select-Object -First 1) {
    throw 'The staging tree contains a reparse point.'
}
$activeProcesses = @(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" |
    Where-Object { $_.CommandLine -match [regex]::Escape((Split-Path -Leaf $stage)) })
if ($activeProcesses.Count) { throw 'Shut down the staged game and server before changing files.' }

$backup = [IO.Path]::GetFullPath($ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($BackupDir))
$parent = Split-Path -Parent $backup
Assert-OrdinaryPath $parent
if ($backup.Equals($stage, [StringComparison]::OrdinalIgnoreCase) -or
        $backup.StartsWith($stage + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Backup must be outside staging.'
}
$allowed = @('rdp-military-core-1.0.0.jar', 'rdpcore-1.0.0.jar', 'rdpchunkrewriter-1.0.0.jar',
    'lostcities-reanimated-1.0.0-rdp-statefix.jar')
$saves = Join-Path $game 'saves'
$saveBackup = Join-Path $backup 'saves'

function Get-TreeHashes([string]$Root) {
    foreach ($file in Get-ChildItem -LiteralPath $Root -Recurse -File -Force) {
        "$($file.FullName.Substring($Root.Length + 1)) $((Get-FileHash -LiteralPath $file.FullName).Hash)"
    }
}

function Copy-CheckedTree([string]$From, [string]$To) {
    Assert-OrdinaryPath $From
    if (Get-ChildItem -LiteralPath $From -Recurse -Force -Attributes ReparsePoint | Select-Object -First 1) {
        throw "Save source contains a reparse point: $From"
    }
    $expected = @(Get-TreeHashes $From)
    $null = & robocopy.exe $From $To /E /XJ /R:1 /W:1 /NJH /NJS /NP /NDL /NFL
    if ($LASTEXITCODE -gt 7 -or !(Test-Path -LiteralPath $To)) { throw "Failed to copy save tree: $From" }
    $actual = @(Get-TreeHashes $To)
    if ($expected.Count -ne $actual.Count -or
        ($expected.Count -gt 0 -and (Compare-Object $expected $actual))) {
        throw "Save tree changed during backup or restore: $From"
    }
    $actual
}

function Install-CheckedFile([string]$From, [string]$To, [string]$Hash) {
    if ((Get-FileHash -LiteralPath $From).Hash -ne $Hash) { throw "Hash mismatch: $From" }
    $tmp = "$To.$([Guid]::NewGuid()).tmp"
    $replaced = "$tmp.replaced"
    try {
        Copy-Item -LiteralPath $From -Destination $tmp
        if ((Get-FileHash -LiteralPath $tmp).Hash -ne $Hash) { throw "Copy hash mismatch: $tmp" }
        if (Test-Path -LiteralPath $To) {
            [IO.File]::Replace($tmp, $To, $replaced)
        } else {
            [IO.File]::Move($tmp, $To)
        }
    } finally {
        if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp }
        if (Test-Path -LiteralPath $replaced) { Remove-Item -LiteralPath $replaced }
    }
}

function Restore-Jars($Entries) {
    foreach ($entry in $Entries) {
        if ($entry.name -cnotin $allowed) { throw 'Unexpected rollback JAR name.' }
        $destination = Join-Path $mods $entry.name
        if ($entry.previous) {
            Install-CheckedFile (Join-Path $backup $entry.name) $destination $entry.previous
        } elseif (Test-Path -LiteralPath $destination) {
            if ((Get-FileHash -LiteralPath $destination).Hash -ne $entry.candidate) {
                throw "Staging file changed since installation: $destination"
            }
            Remove-Item -LiteralPath $destination
        }
    }
}

$receipt = Join-Path $backup 'staging-receipt.json'
$profileDirectory = Join-Path $game 'config/rdp-military-core/v3'
$profileDestination = Join-Path $profileDirectory 'profile.json'

function Restore-Profile($Entry) {
    if (!$Entry) { return }
    if ($Entry.previous) {
        Install-CheckedFile (Join-Path $backup 'profile.json') $profileDestination $Entry.previous
    } elseif (Test-Path -LiteralPath $profileDestination) {
        if ((Get-FileHash -LiteralPath $profileDestination).Hash -ne $Entry.candidate) {
            throw 'Profile changed after installation.'
        }
        Remove-Item -LiteralPath $profileDestination
    }
}

if ($Rollback) {
    Assert-OrdinaryPath $backup
    $saved = Get-Content -LiteralPath $receipt -Raw | ConvertFrom-Json
    if ($saved.stage -ine $stage) { throw 'Backup belongs to another staging instance.' }
    $restoreDir = $null
    if ($saved.saveBackup) {
        $restoreDir = Join-Path $game "saves.restore-$([Guid]::NewGuid())"
        $restoredHashes = @(Copy-CheckedTree $saveBackup $restoreDir)
        $expectedHashes = @($saved.saveHashes | Where-Object { $_ })
        if ($restoredHashes.Count -ne $expectedHashes.Count -or
            ($expectedHashes.Count -gt 0 -and (Compare-Object $expectedHashes $restoredHashes))) {
            throw 'The saved-world backup disagrees with its install receipt.'
        }
    } elseif (Get-ChildItem -LiteralPath $saves -Directory -ErrorAction SilentlyContinue | Select-Object -First 1) {
        throw 'Preserve disposable test saves outside the instance before JAR rollback.'
    }
    Restore-Jars $saved.entries
    Restore-Profile $saved.profile
    if ($restoreDir) {
        if (Test-Path -LiteralPath $saves) {
            Assert-OrdinaryPath $saves
            $previousSaves = Join-Path $game "saves.before-rollback-$([Guid]::NewGuid())"
            [IO.Directory]::Move($saves, $previousSaves)
        }
        [IO.Directory]::Move($restoreDir, $saves)
        Write-Output "Restored the pre-install save set. Candidate saves were retained at $previousSaves"
    }
    Write-Output "Restored previous staged JAR and profile hashes using $receipt"
    return
}

$package = (Get-Item -LiteralPath $PackageDir).FullName
$manifest = Get-Content -LiteralPath (Join-Path $package 'artifacts.json') -Raw | ConvertFrom-Json
foreach ($dependency in $manifest.dependencies) {
    if ($dependency.name -notmatch '^[^/\\:]+\.jar$' -or $dependency.sha256 -notmatch '^[A-Fa-f0-9]{64}$') {
        throw 'Unexpected dependency name or hash.'
    }
    $file = Join-Path $mods $dependency.name
    if (!(Test-Path -LiteralPath $file -PathType Leaf) -or (Get-FileHash -LiteralPath $file).Hash -ne $dependency.sha256) {
        throw "Staging dependency does not match the package: $($dependency.name)"
    }
}
$profileEntry = $null
if ($manifest.profiles) {
    $match = @($manifest.profiles | Where-Object name -CEQ $Profile)
    if ($match.Count -ne 1 -or $match[0].sha256 -notmatch '^[A-Fa-f0-9]{64}$') {
        throw "Missing or ambiguous package profile $Profile"
    }
    $profileSource = Join-Path $package "profiles/$Profile.json"
    $profileHash = (Get-FileHash -LiteralPath $profileSource).Hash
    if ($profileHash -ne $match[0].sha256) { throw "Invalid profile hash: $profileSource" }
    $document = Get-Content -LiteralPath $profileSource -Raw | ConvertFrom-Json
    $expectedFields = @('schema_version','profile','notice_cooldown_ticks','notice_lifetime_ticks')
    $allowedFields = $expectedFields + 'sites'
    if (@($expectedFields | Where-Object { $_ -cnotin $document.PSObject.Properties.Name }).Count -or
        @($document.PSObject.Properties.Name | Where-Object { $_ -cnotin $allowedFields }).Count -or
        $document.schema_version -ne 3 -or $document.profile -cne $Profile -or
        ($document.notice_cooldown_ticks -isnot [int] -and $document.notice_cooldown_ticks -isnot [long]) -or
        ($document.notice_lifetime_ticks -isnot [int] -and $document.notice_lifetime_ticks -isnot [long]) -or
        $document.notice_cooldown_ticks -lt 20 -or $document.notice_cooldown_ticks -gt 72000 -or
        $document.notice_lifetime_ticks -lt 10 -or $document.notice_lifetime_ticks -gt $document.notice_cooldown_ticks) {
        throw "Invalid V3 profile $Profile"
    }
    if ('sites' -cin $document.PSObject.Properties.Name) {
        if ($document.sites -isnot [pscustomobject]) { throw "Expected sites object in $Profile" }
        $siteRanges = @{
            natural_sites_per_tick = @(1,32)
            discovery_queue_limit = @(4,4096)
            spawn_retry_ticks = @(1,1200)
            launch_window_ticks = @(20,72000)
            report_recipient_limit = @(0,32)
        }
        $siteFlags = @('cross_site_reports','manual_launches','native_defense','nuclear_escalation')
        foreach ($setting in $document.sites.PSObject.Properties) {
            if ($setting.Name -cin $siteRanges.Keys) {
                $range = $siteRanges[$setting.Name]
                if (($setting.Value -isnot [int] -and $setting.Value -isnot [long]) -or
                        $setting.Value -lt $range[0] -or $setting.Value -gt $range[1]) {
                    throw "Invalid $($setting.Name) in $Profile"
                }
            } elseif ($setting.Name -cnotin $siteFlags -or $setting.Value -isnot [bool]) {
                throw "Invalid site setting $($setting.Name) in $Profile"
            }
        }
    }
    $previousProfile = if (Test-Path -LiteralPath $profileDestination) {
        (Get-FileHash -LiteralPath $profileDestination).Hash
    }
    $profileEntry = [ordered]@{ name = $Profile; previous = $previousProfile; candidate = $profileHash }
    Write-Output "Profile $Profile $previousProfile -> $profileHash"
}
$names = @($manifest.jars | ForEach-Object { $_.name })
if (!$names.Count -or 'rdp-military-core-1.0.0.jar' -cnotin $names -or
        @($names | Sort-Object -Unique).Count -ne $names.Count) {
    throw 'Package must contain exactly one Military candidate.'
}
$unexpected = @(Get-ChildItem -LiteralPath $mods -File -Filter 'rdp-military-core*.jar' |
    Where-Object Name -CNE 'rdp-military-core-1.0.0.jar')
if ($unexpected.Count) { throw 'The staging mods directory has another active Military JAR.' }
$entries = @(foreach ($entry in $manifest.jars) {
    if ($entry.name -cnotin $allowed -or $entry.sha256 -notmatch '^[A-Fa-f0-9]{64}$') {
        throw 'Unexpected artifact name or hash.'
    }
    $source = Join-Path $package $entry.name
    if ((Get-FileHash -LiteralPath $source).Hash -ne $entry.sha256) { throw "Invalid package JAR: $source" }
    $destination = Join-Path $mods $entry.name
    $previous = if (Test-Path -LiteralPath $destination) { (Get-FileHash -LiteralPath $destination).Hash }
    if ($entry.baseSha256 -and $previous -ne $entry.baseSha256) {
        throw "The staged base archive differs from the required input for $($entry.name)"
    }
    [ordered]@{ name = $entry.name; previous = $previous; candidate = $entry.sha256 }
})
$entries | ForEach-Object { Write-Output "$($_.name) $($_.previous) -> $($_.candidate)" }
if (!$Apply) { return }
if (Test-Path -LiteralPath $backup) { throw 'Use a new backup directory.' }
$backupSaves = $PreserveSaves -and (Test-Path -LiteralPath $saves -PathType Container)
if (!$backupSaves -and (Get-ChildItem -LiteralPath $saves -Directory -ErrorAction SilentlyContinue |
        Select-Object -First 1)) {
    throw 'Use -PreserveSaves to back up the cloned worlds with the installed JARs and profile.'
}
$null = New-Item -Path $backup -ItemType Directory
$saveHashes = @()
if ($backupSaves) { $saveHashes = @(Copy-CheckedTree $saves $saveBackup) }
foreach ($entry in $entries) {
    if ($entry.previous) {
        Install-CheckedFile (Join-Path $mods $entry.name) (Join-Path $backup $entry.name) $entry.previous
    }
}
if ($profileEntry.previous) {
    Install-CheckedFile $profileDestination (Join-Path $backup 'profile.json') $profileEntry.previous
}
[ordered]@{ schemaVersion = 3; stage = $stage; entries = $entries; profile = $profileEntry
    saveBackup = $backupSaves; saveHashes = $saveHashes } |
    ConvertTo-Json -Depth 5 |
    Set-Content -LiteralPath $receipt -Encoding UTF8
try {
    foreach ($entry in $entries) {
        Install-CheckedFile (Join-Path $package $entry.name) (Join-Path $mods $entry.name) $entry.candidate
    }
    if ($profileEntry) {
        $null = New-Item -Path $profileDirectory -ItemType Directory -Force
        Install-CheckedFile $profileSource $profileDestination $profileEntry.candidate
    }
} catch {
    Restore-Jars $entries
    Restore-Profile $profileEntry
    throw
}
Write-Output "Staged candidate with receipt $receipt"
