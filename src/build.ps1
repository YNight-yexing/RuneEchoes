$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$jdk=$env:JAVA_HOME
& "$jdk/bin/javac" -encoding UTF-8 -d ../app MazeGame.java Well.java
if($LASTEXITCODE){throw "Java failed"}
Push-Location ../app
$files=(Get-ChildItem *.class).Name
& "$jdk/bin/jar" uf RuneEchoes.jar @files
Pop-Location
& "$jdk/bin/jar" uf ../app/RuneEchoes.jar art/Tide.png
if($LASTEXITCODE){throw "Jar failed"}
g++ -std=c++17 -O2 -shared -static -I"$jdk/include" -I"$jdk/include/win32" Ruins.cpp -o ../app/Ruins.dll -lopengl32 -lglu32 -lgdi32 -limm32
if($LASTEXITCODE){throw "GL failed"}

