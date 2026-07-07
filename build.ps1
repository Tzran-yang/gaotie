$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$JdkBin = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.12\bin'
$Javac = Join-Path $JdkBin 'javac.exe'
$Jar = Join-Path $JdkBin 'jar.exe'
$Jpackage = Join-Path $JdkBin 'jpackage.exe'
$MysqlJarCandidates = @(
  'C:\Program Files\MySQL\MySQL Server 5.7\lib\mysql-connector-j-8.0.31\mysql-connector-j-8.0.31.jar',
  "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\8.0.33\mysql-connector-j-8.0.33.jar"
)
$MysqlJar = $MysqlJarCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1

if (-not (Test-Path $Javac)) { throw "未找到 javac: $Javac" }
if (-not (Test-Path $Jpackage)) { throw "未找到 jpackage: $Jpackage" }
if (-not $MysqlJar) { throw "未找到 MySQL JDBC 驱动 jar" }

$BuildDir = Join-Path $ProjectRoot 'build'
$ClassesDir = Join-Path $BuildDir 'classes'
$PackageInput = Join-Path $BuildDir 'package-input'
$DistDir = Join-Path $ProjectRoot 'dist'

Remove-Item -Recurse -Force $BuildDir, $DistDir -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $ClassesDir, $PackageInput, $DistDir | Out-Null

$Sources = Get-ChildItem -Path (Join-Path $ProjectRoot 'src') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }
& $Javac -encoding UTF-8 -cp $MysqlJar -d $ClassesDir $Sources
if ($LASTEXITCODE -ne 0) { throw 'javac 编译失败' }

$Manifest = Join-Path $BuildDir 'MANIFEST.MF'
Set-Content -Path $Manifest -Encoding ASCII -Value @"
Manifest-Version: 1.0
Main-Class: com.gaotie.Main
Class-Path: lib/mysql-connector-j.jar

"@

$AppJar = Join-Path $PackageInput 'gaotie-booking.jar'
& $Jar cfm $AppJar $Manifest -C $ClassesDir .
if ($LASTEXITCODE -ne 0) { throw 'jar 打包失败' }

$LibDir = Join-Path $PackageInput 'lib'
New-Item -ItemType Directory -Force -Path $LibDir | Out-Null
Copy-Item $MysqlJar (Join-Path $LibDir 'mysql-connector-j.jar')

& $Jpackage `
  --type app-image `
  --name 'GaotieBookingSystem' `
  --app-version '1.0.0' `
  --vendor 'Codex' `
  --input $PackageInput `
  --main-jar 'gaotie-booking.jar' `
  --main-class 'com.gaotie.Main' `
  --dest $DistDir `
  --java-options '-Dfile.encoding=UTF-8'
if ($LASTEXITCODE -ne 0) { throw 'jpackage 打包失败' }

Write-Host "Build completed: $(Join-Path $DistDir 'GaotieBookingSystem\GaotieBookingSystem.exe')"
