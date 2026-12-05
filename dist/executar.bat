@echo off
cd /d "%~dp0"
java -jar CineREST.jar
if errorlevel 1 pause
