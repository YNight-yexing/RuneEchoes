param([string]$JavaHome=$env:JAVA_HOME,[string]$Engine=$env:UE_ENGINE,[switch]$BuildOnly)
$ErrorActionPreference='Stop'
if (!$JavaHome) {
    $javac=Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($javac) { $JavaHome=Split-Path (Split-Path $javac.Source) }
}
if (!$JavaHome -or !(Test-Path "$JavaHome/bin/jpackage.exe")) {throw "Set JAVA_HOME to a full JDK 21 directory."}
if (!$Engine) {
    $Engine=Get-PSDrive -PSProvider FileSystem | ForEach-Object {
        foreach($folder in 'Program Files/Epic Games','Program Files (x86)/Epic Games','Epic Games','') {
            $candidate=Join-Path $_.Root "$folder/UE_5.9/Engine".TrimStart('/')
            if(Test-Path "$candidate/Binaries/Win64/UnrealEditor-Cmd.exe") {$candidate}
        }
    } | Select-Object -First 1
}
if (!$Engine -or !(Test-Path "$Engine/Binaries/Win64/UnrealEditor-Cmd.exe")) {throw "Set UE_ENGINE to the Engine folder of UE 5.9."}
Write-Host "Building Java and UE5. Logs are under Build/<timestamp>."
& "$PSScriptRoot/tools/build.ps1" -JavaHome $JavaHome -ue $Engine -Launch:(-not $BuildOnly)

