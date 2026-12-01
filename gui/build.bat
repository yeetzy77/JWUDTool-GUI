@echo off
rem Builds JWUDTool-GUI.jar (needs a JDK 8 or newer).
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac --release 8 -d out src\*.java || exit /b 1
jar cfm JWUDTool-GUI.jar manifest.txt -C out .
echo Built JWUDTool-GUI.jar
