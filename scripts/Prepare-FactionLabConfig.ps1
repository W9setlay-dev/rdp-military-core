[CmdletBinding()]
param(
    [string]$Source = 'D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\config\rdp-military-core',
    [string]$Output
)
$ErrorActionPreference = 'Stop'
$repository = Split-Path -Parent $PSScriptRoot
$sourceRoot = (Get-Item -LiteralPath $Source).FullName
if (!$Output) { $Output = Join-Path $repository ('build\release-evidence\lab-config-candidate-' + (Get-Date -Format 'yyyyMMdd-HHmmss')) }
$outputRoot = [IO.Path]::GetFullPath($Output)
if ($outputRoot.Equals($sourceRoot, [StringComparison]::OrdinalIgnoreCase) -or
    $outputRoot.StartsWith($sourceRoot + '\', [StringComparison]::OrdinalIgnoreCase)) { throw 'Candidate output must be outside the live configuration.' }
if (Test-Path -LiteralPath $outputRoot) { throw 'Preserve existing evidence; choose a new output directory.' }
New-Item -ItemType Directory -Path $outputRoot | Out-Null
$candidateRoot = Join-Path $outputRoot 'rdp-military-core'
Copy-Item -LiteralPath $sourceRoot -Destination $candidateRoot -Recurse
$changes = @()
$jsonCount = 0
foreach ($candidateFile in Get-ChildItem -LiteralPath $candidateRoot -Recurse -File -Filter '*.json') {
    $null = Get-Content -LiteralPath $candidateFile.FullName -Raw | ConvertFrom-Json
    $jsonCount++
}
$sitePath = Join-Path $candidateRoot 'v3\recurrent-complex-sites.json'
$sites = Get-Content -LiteralPath $sitePath -Raw | ConvertFrom-Json
foreach ($site in $sites.sites) {
    foreach ($strike in $site.strikes) {
        if ($strike.maxLaunches -gt $strike.initialStock) {
            $changes += [pscustomobject]@{file='v3/recurrent-complex-sites.json';site=$site.id;strike=$strike.id;
                property='maxLaunches';before=$strike.maxLaunches;after=$strike.initialStock;
                reason='Preserve finite initial stock and prohibit unfunded launches'}
            $strike.maxLaunches = $strike.initialStock
        }
    }
}
if ($changes.Count) { [IO.File]::WriteAllText($sitePath, ($sites | ConvertTo-Json -Depth 100) + [Environment]::NewLine, [Text.UTF8Encoding]::new($false)) }
$manifest = @()
foreach ($sourceFile in Get-ChildItem -LiteralPath $sourceRoot -Recurse -File) {
    $relative = $sourceFile.FullName.Substring($sourceRoot.Length + 1)
    $manifest += [pscustomobject]@{path=$relative;sourceSha256=(Get-FileHash -LiteralPath $sourceFile.FullName).Hash;
        candidateSha256=(Get-FileHash -LiteralPath (Join-Path $candidateRoot $relative)).Hash}
}
$report = [pscustomobject]@{source=$sourceRoot;candidate=$candidateRoot;jsonFiles=$jsonCount;changes=$changes;files=$manifest;
    validation='JSON syntax checked; owning runtime validators and native provider checks are still required';installed=$false}
[IO.File]::WriteAllText((Join-Path $outputRoot 'manifest.json'), ($report | ConvertTo-Json -Depth 10), [Text.UTF8Encoding]::new($false))
Write-Output "Prepared $jsonCount JSON files; corrected $($changes.Count) invalid strike limits."
Write-Output "Candidate: $candidateRoot"
