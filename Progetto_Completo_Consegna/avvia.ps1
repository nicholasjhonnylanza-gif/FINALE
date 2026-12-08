$ErrorActionPreference = "SilentlyContinue"
Set-Location $PSScriptRoot

$javac = Get-ChildItem -Path "$env:USERPROFILE\jdk-17", "C:\Program Files", "C:\Program Files (x86)" -Filter "javac.exe" -Recurse -Depth 5 | Select-Object -First 1 -ExpandProperty FullName
if (-not $javac) {
    Write-Host "[ERRORE] JDK non trovato sul PC." -ForegroundColor Red
    pause
    exit 1
}
$javaBin = Split-Path $javac
$env:JAVA_HOME = Split-Path $javaBin
$env:PATH = "$javaBin;$env:USERPROFILE\apache-maven-3.9.9\bin;$env:PATH"

if (-not (Get-Command mvn)) {
    $mvnCmd = Get-ChildItem -Path "$env:USERPROFILE", "C:\Program Files", "C:\Program Files (x86)" -Filter "mvn.cmd" -Recurse -Depth 5 | Select-Object -First 1 -ExpandProperty FullName
    if ($mvnCmd) {
        $mvnBin = Split-Path $mvnCmd
        $env:PATH = "$mvnBin;$env:PATH"
    }
}

$serverModules = @("server-auth", "server-outbox", "server-inbox")
$missingJar = $false
foreach ($mod in $serverModules) {
    $jar = Get-ChildItem -Path "$mod\target" -Filter "*.jar" | Where-Object { $_.Name -notlike "original-*" } | Select-Object -First 1
    if (-not $jar) { $missingJar = $true }
}

if ($missingJar) {
    Write-Host "[INFO] File .jar mancanti: avvio mvn package..." -ForegroundColor Yellow
    mvn package -DskipTests
}

foreach ($port in @(5001, 5002, 5003)) {
    Get-NetTCPConnection -LocalPort $port | ForEach-Object {
        Stop-Process -Id $_.OwningProcess -Force
    }
}
Start-Sleep -Seconds 1

foreach ($mod in $serverModules) {
    $jar = Get-ChildItem -Path "$mod\target" -Filter "*.jar" | Where-Object { $_.Name -notlike "original-*" } | Select-Object -First 1
    if ($jar) {
        Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$PWD'; `$env:PATH='$javaBin;' + `$env:PATH; java -jar '$($jar.FullName)' config/server.properties"
    }
}

Start-Sleep -Seconds 2
Write-Host "[INFO] Avvio client JavaFX..." -ForegroundColor Green
mvn -f "mail-client\pom.xml" javafx:run
