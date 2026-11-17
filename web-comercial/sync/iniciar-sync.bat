@echo off
rem Deja corriendo el sincronizador del catalogo. Cerrar esta ventana lo detiene.
rem Para que arranque solo con Windows, ver el README (Programador de tareas).
chcp 65001 >nul
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 -jar ventcontrol-sync.jar --config sync.properties
pause
