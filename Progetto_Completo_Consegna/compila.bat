@echo off
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$javac = Get-ChildItem -Path \"$env:USERPROFILE\jdk-17\", 'C:\Program Files' -Filter 'javac.exe' -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName; " ^
  "$javaBin = Split-Path $javac; " ^
  "$env:JAVA_HOME = Split-Path $javaBin; " ^
  "$env:PATH = \"$javaBin;$env:USERPROFILE\apache-maven-3.9.9\bin;$env:PATH\"; " ^
  "mvn clean package"
pause
