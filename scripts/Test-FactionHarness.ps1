[CmdletBinding()]
param([switch]$Focused, [switch]$Fixture, [switch]$LabApi, [string]$JavaHome)
$ErrorActionPreference = 'Stop'
$repository = Split-Path -Parent $PSScriptRoot
if (!$JavaHome) { $JavaHome = Join-Path (Split-Path -Parent $repository) 'jdk-1.8.0' }
if (!(Test-Path -LiteralPath (Join-Path $JavaHome 'bin/javac.exe'))) { throw 'Supply -JavaHome pointing to a Java 8 JDK.' }
if (!(Test-Path -LiteralPath (Join-Path $repository 'gradle-local.properties'))) { throw 'Configure full-pack API paths in gradle-local.properties first.' }
$previousJava = $env:JAVA_HOME
$previousPath = $env:PATH
Push-Location $repository
try {
    $env:JAVA_HOME = $JavaHome
    $env:PATH = (Join-Path $JavaHome 'bin') + ';' + $env:PATH
    $arguments = @('test')
    if ($Focused) { $arguments += @('--tests', 'com.rdp.militarycore.testing.*') }
    else { $arguments += 'reobfJar' }
    if ($Fixture) { $arguments += 'reobfAirDefenseFixtureJar' }
    if ($LabApi) {
        $installedMcHeli = 'D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\mcheli-ce-1.5.1.jar'
        if (!(Test-Path -LiteralPath $installedMcHeli)) { throw 'The installed RDP V3 Lab McHeliCE API is unavailable.' }
        $arguments += "-PmcheliJar=$installedMcHeli"
    }
    $arguments += @('-PrdpBuildProfile=fullPack', '--no-daemon', '--max-workers=1', '-Dorg.gradle.jvmargs=-Xmx1024m')
    & .\gradlew.bat @arguments
    if ($LASTEXITCODE -ne 0) { throw "Harness verification failed with exit code $LASTEXITCODE." }
} finally {
    Pop-Location
    $env:JAVA_HOME = $previousJava
    $env:PATH = $previousPath
}
