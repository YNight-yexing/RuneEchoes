param(
    [Parameter(Mandatory)] [string]$JavaHome,
    [string]$ue,
    [switch]$JavaOnly, [switch]$Launch
)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$jdk=Join-Path (Resolve-Path $JavaHome) bin
if(!$JavaOnly){
    if(!$ue){throw 'Specify -ue with the Unreal Engine directory, or use -JavaOnly.'}
    $ue=(Resolve-Path $ue).Path
}
function Assert-Success([string]$step){
    if($LASTEXITCODE -ne 0){throw "$step failed with exit code $LASTEXITCODE"}
}
Push-Location $root
try {
    $out=Join-Path $root ("Build/" + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
    New-Item -ItemType Directory "$out/classes","$out/launcher","$out/tests" | Out-Null
    $sources=(Get-ChildItem game/src/runeechoes -Filter *.java -File).FullName
    & "$jdk/javac" -encoding UTF-8 -d "$out/classes" $sources
    Assert-Success 'javac'
    $jar="$out/launcher/Core.jar"
    & "$jdk/jar" --create --file $jar -C "$out/classes" . -C assets/UI art
    Assert-Success 'jar'
    $tests=(Get-ChildItem game/tests/runeechoes -Filter *.java -File).FullName
    & "$jdk/javac" -encoding UTF-8 -cp $jar -d "$out/tests" $tests
    Assert-Success 'compile tests'
    Push-Location "$out/tests"
    try {
        foreach($test in 'DomainTest','ReleaseTest','UITest','WeaveTest'){
            & "$jdk/java" "-Duser.home=$out/tests" -cp "$jar;$out/tests" "runeechoes.$test"
            Assert-Success $test
        }
    } finally {Pop-Location}
    if($JavaOnly){Write-Output $jar;return}
    foreach($inputPath in 'assets/Originals/R1.glb','assets/Meshes/R59.glb','assets/UE5_Nocturne_Forge_Pack/HDRIs/*04*.exr','assets/Body28.glb','unreal/Content/RelicSword/Meshes/SM_RelicSword.uasset'){
        if(!(Test-Path $inputPath)){throw "Missing $inputPath. See README.md"}
    }
    $project="$root\unreal\Echo.uproject"
    foreach($script in 'originals','upgrade','nocturne','look142','tide'){
        & "$ue/Binaries/Win64/UnrealEditor-Cmd.exe" "$root\unreal\Forge.uproject" -run=pythonscript "-script=$PSScriptRoot\unreal\$script.py" -unattended -nosound -AllowCommandletRendering *> "$out/$script.log"
        Assert-Success "$script (see $out/$script.log)"
    }
    & "$ue/Build/BatchFiles/Build.bat" EchoEditor Win64 Development "-Project=$project" -WaitMutex *> "$out/build.log"
    Assert-Success "UE (see $out/build.log)"
    & "$ue/Build/BatchFiles/RunUAT.bat" BuildCookRun "-project=$project" -noP4 -AdditionalCookerOptions=-NoZenStore -platform=Win64 -clientconfig=Shipping -build -cook -stage -compressed -pak -archive "-archivedirectory=$out\Dist" -unattended -utf8output *> "$out/ship.log"
    Assert-Success "Shipping (see $out/ship.log)"
    & "$jdk/jpackage" --type app-image --name RuneEchoes --app-version 15.2 --input "$out/launcher" --main-jar Core.jar --main-class runeechoes.Bridge --add-modules java.desktop,java.logging,jdk.charsets --dest "$out/Release" --java-options "-Dsun.java2d.uiScale=1"
    Assert-Success 'jpackage'
    $game="$out/Release/RuneEchoes"
    robocopy "$out/Dist/Windows" "$game/UE" /E /XF *.pdb Manifest*.txt /NFL /NDL /NJH /NJS
    if($LASTEXITCODE -ge 8){throw 'UE copy failed'}

    Write-Output "$game/RuneEchoes.exe"
    if ($Launch) { Start-Process -FilePath "$game/RuneEchoes.exe" -WorkingDirectory $game }
} finally {Pop-Location}

