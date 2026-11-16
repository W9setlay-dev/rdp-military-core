[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $LostCitiesJar,
    [Parameter(Mandatory)][string] $RtgcJar,
    [Parameter(Mandatory)][string] $ForgeSrgJar,
    [Parameter(Mandatory)][string] $JavaHome,
    [Parameter(Mandatory)][string] $OutputDirectory
)

$ErrorActionPreference = 'Stop'
$pins = @(
    @{ Path = $LostCitiesJar; Hash = '12BE287E6358D6C58E4BCDD0BA2998B861501BEB71D817B23C95E1AC5BB9BBB9' },
    @{ Path = $RtgcJar; Hash = 'FD5F2C1FB9AF20198832C0AC62834E5F5189A2DE66648BFFC02605299425F76E' }
)
foreach ($pin in $pins) {
    if ((Get-FileHash -LiteralPath $pin.Path).Hash -ne $pin.Hash) {
        throw "Archive hash differs from the pinned Lab build at $($pin.Path)"
    }
}

$out = (New-Item -ItemType Directory -Path $OutputDirectory -ErrorAction Stop).FullName
$classes = (New-Item -ItemType Directory -Path (Join-Path $out 'classes')).FullName
$entry = 'mcjty/lostcities/dimensions/world/LostWorldTypeAdapter'
$source = Join-Path (Split-Path -Parent $PSScriptRoot) "integration/rtgc/$entry.java"
$classpath = @($ForgeSrgJar, $LostCitiesJar, $RtgcJar) -join ';'
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -source 8 -target 8 -classpath $classpath -d $classes $source
if ($LASTEXITCODE -ne 0) { throw 'Lost Cities compatibility compilation failed' }

$candidate = Join-Path $out (Split-Path -Leaf $LostCitiesJar)
Copy-Item -LiteralPath $LostCitiesJar -Destination $candidate
& (Join-Path $JavaHome 'bin/jar.exe') uf $candidate -C $classes "$entry.class"
if ($LASTEXITCODE -ne 0) { throw 'Could not assemble Lost Cities compatibility candidate' }
Get-FileHash -LiteralPath $candidate
