param([Parameter(Mandatory)]$ue,[Parameter(Mandatory)]$JavaHome)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$jdk=Join-Path $JavaHome bin
if(!(Test-Path Originals/R1.glb)){throw 'Copy Sources/Originals and Sources/Meshes from release first'}
New-Item -Force -ItemType Directory classes,launcher,Release,Content | Out-Null
& "$jdk/javac" -encoding UTF-8 -d classes src/MazeGame.java src/Weave.java src/Stage.java src/Bridge.java src/Walk.java src/WeaveTest.java src/ReleaseTest.java src/UITest.java; if(!$?){exit 1}; & "$jdk/jar" --create --file Core.jar -C classes . -C UI art; & "$jdk/java" -cp Core.jar WeaveTest
if($LASTEXITCODE){throw 'Java test failed'}
foreach($script in 'originals','upgrade','nocturne','look142','tide'){
 & "$ue/Binaries/Win64/UnrealEditor-Cmd.exe" "$pwd\Forge.uproject" -run=pythonscript "-script=$pwd\$script.py" -unattended -nosound -AllowCommandletRendering
 if($LASTEXITCODE){throw $script}
}
& "$ue/Build/BatchFiles/Build.bat" EchoEditor Win64 Development "-Project=$pwd\Echo.uproject" -WaitMutex *> build.log; Get-Content build.log -Tail 10; if($LASTEXITCODE -eq 0){& "$ue/Build/BatchFiles/RunUAT.bat" BuildCookRun "-project=$pwd\Echo.uproject" -noP4 -AdditionalCookerOptions=-NoZenStore -platform=Win64 -clientconfig=Shipping -build -cook -stage -compressed -pak -archive "-archivedirectory=$pwd\Dist" -unattended -utf8output *> ship.log; Get-Content ship.log -Tail 6}
if($LASTEXITCODE){throw 'Build failed'}
Copy-Item Core.jar launcher; & "$jdk/jpackage" --type app-image --name RuneEchoes --app-version 15.1 --input launcher --main-jar Core.jar --main-class Bridge --add-modules java.desktop,java.logging,jdk.charsets --dest Release --java-options "-Dsun.java2d.uiScale=1"
if($LASTEXITCODE){throw 'jpackage failed'}
robocopy Dist\Windows Release\RuneEchoes\UE /E /XF *.pdb Manifest*.txt /NFL /NDL /NJH /NJS
if($LASTEXITCODE -ge 8){throw 'copy failed'}

