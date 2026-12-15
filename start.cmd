@echo off
setlocal
cd /d "%~dp0"
set "JAR=target\MultiCLIA-jar-with-dependencies.jar"
if not exist "%JAR%" (
  call mvn -q package -DskipTests
  if errorlevel 1 exit /b 1
)
java -jar "%JAR%"
