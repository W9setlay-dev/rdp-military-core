[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$StageInstance,
    [Parameter(Mandatory)][string]$PackageDir,
    [Parameter(Mandatory)][string]$BackupDir,
    [ValidateSet('balanced-post-harvest','hardcore-ongoing-collapse','story','debug-fixture','minimal-safe')]
    [string]$Profile = 'balanced-post-harvest',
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
$allowed = @('rdp-military-core-1.0.0.jar', 'rdpcore-1.0.0.jar', 'rdpchunkrewriter-1.0.0.jar')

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
    if (Get-ChildItem -LiteralPath (Join-Path $game 'saves') -Directory -ErrorAction SilentlyContinue |
            Select-Object -First 1) {
        throw 'Preserve disposable test saves outside the instance before JAR rollback.'
    }
    Restore-Jars $saved.entries
    Restore-Profile $saved.profile
    Write-Output "Restored previous staged JAR and profile hashes using $receipt"
    return
}

$package = (Get-Item -LiteralPath $PackageDir).FullName
$manifest = Get-Content -LiteralPath (Join-Path $package 'artifacts.json') -Raw | ConvertFrom-Json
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
    if (@($document.PSObject.Properties.Name).Count -ne $expectedFields.Count -or
        @($document.PSObject.Properties.Name | Where-Object { $_ -cnotin $expectedFields }).Count -or
        $document.schema_version -ne 3 -or $document.profile -cne $Profile -or
        ($document.notice_cooldown_ticks -isnot [int] -and $document.notice_cooldown_ticks -isnot [long]) -or
        ($document.notice_lifetime_ticks -isnot [int] -and $document.notice_lifetime_ticks -isnot [long]) -or
        $document.notice_cooldown_ticks -lt 20 -or $document.notice_cooldown_ticks -gt 72000 -or
        $document.notice_lifetime_ticks -lt 10 -or $document.notice_lifetime_ticks -gt $document.notice_cooldown_ticks) {
        throw "Invalid V3 profile $Profile"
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
    [ordered]@{ name = $entry.name; previous = $previous; candidate = $entry.sha256 }
})
$entries | ForEach-Object { Write-Output "$($_.name) $($_.previous) -> $($_.candidate)" }
if (!$Apply) { return }
if (Test-Path -LiteralPath $backup) { throw 'Use a new backup directory.' }
if (Get-ChildItem -LiteralPath (Join-Path $game 'saves') -Directory -ErrorAction SilentlyContinue |
        Select-Object -First 1) {
    throw 'Stage a new candidate in a clone without saved worlds.'
}
$null = New-Item -Path $backup -ItemType Directory
foreach ($entry in $entries) {
    if ($entry.previous) {
        Install-CheckedFile (Join-Path $mods $entry.name) (Join-Path $backup $entry.name) $entry.previous
    }
}
if ($profileEntry.previous) {
    Install-CheckedFile $profileDestination (Join-Path $backup 'profile.json') $profileEntry.previous
}
[ordered]@{ schemaVersion = 2; stage = $stage; entries = $entries; profile = $profileEntry } | ConvertTo-Json -Depth 5 |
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
