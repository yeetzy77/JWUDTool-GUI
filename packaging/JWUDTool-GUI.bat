@echo off
rem Starts JWUDTool GUI without a console window. Needs Java 8 or newer.
start "" javaw -jar "%~dp0JWUDTool-GUI.jar" %*
