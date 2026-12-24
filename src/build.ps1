$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$jdk=$env:JAVA_HOME
$stage=Join-Path ([IO.Path]::GetTempPath()) ("RuneEchoes-build-"+[guid]::NewGuid())
New-Item -ItemType Directory $stage|Out-Null
$jar=(Resolve-Path ../app/RuneEchoes.jar).Path
Push-Location $stage
& "$jdk/bin/jar" xf $jar art
Pop-Location
if($LASTEXITCODE){throw "Resources failed"}
Copy-Item art/*.png "$stage/art/" -Force
& "$jdk/bin/javac" -encoding UTF-8 -d $stage MazeGame.java Weave.java Bridge.java
if($LASTEXITCODE){throw "Java failed"}
& "$jdk/bin/jar" --create --file "$stage/RuneEchoes.jar" --main-class MazeGame -C $stage art
if($LASTEXITCODE){throw "Jar failed"}
Push-Location $stage
$classes=(Get-ChildItem *.class).Name
& "$jdk/bin/jar" uf RuneEchoes.jar @classes
Pop-Location
if($LASTEXITCODE){throw "Classes failed"}
Copy-Item "$stage/RuneEchoes.jar" $jar -Force
g++ -std=c++17 -O3 -shared -static -I"$jdk/include" -I"$jdk/include/win32" Ruins.cpp -o "$stage/Ruins.dll" -lopengl32 -lglu32 -lgdi32 -limm32
if($LASTEXITCODE){throw "GL failed"}
Copy-Item "$stage/Ruins.dll" ../app/Ruins.dll -Force


windres --preprocessor=gcc --preprocessor-arg=-E --preprocessor-arg=-xc icon.rc -o "$stage/icon.o"
if($LASTEXITCODE){throw "Icon failed"}
g++ -std=c++17 -O2 -static -mwindows -I"$jdk/include" -I"$jdk/include/win32" GodotLauncher.cpp "$stage/icon.o" -o "$stage/RuneEchoes.exe"
if($LASTEXITCODE){throw "Launcher failed"}
Copy-Item "$stage/RuneEchoes.exe" ../RuneEchoes.exe -Force



g++ -DCOMPAT -std=c++17 -O2 -static -mwindows -I"$jdk/include" -I"$jdk/include/win32" GodotLauncher.cpp "$stage/icon.o" -o "$stage/RuneEchoes-compat.exe"
if($LASTEXITCODE){throw "Compatibility launcher failed"}
Copy-Item "$stage/RuneEchoes-compat.exe" ../RuneEchoes-compat.exe -Force


