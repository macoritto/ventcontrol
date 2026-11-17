@echo off
rem ==========================================================================
rem  Prepara los archivos del instalador de VentControl y lo compila.
rem  Uso:   preparar_instalador.bat  "C:\carpeta\donde\estan\las\librerias"
rem  (la carpeta de librerias es la "jar" que usa NetBeans, con jasperreports,
rem   iText, poi, substance, etc. Si ya estan todas en dist\lib, se puede omitir)
rem ==========================================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"
set APP=recursos\app

echo.
echo [1/4] Copiando el programa compilado...
if not exist "..\dist\ventcontrol_1.1.jar" (
  echo   ERROR: no existe dist\ventcontrol_1.1.jar. Compile el proyecto en NetBeans ^(Limpiar y construir^) y vuelva a ejecutar.
  exit /b 1
)
if exist "%APP%" rmdir /s /q "%APP%"
mkdir "%APP%\lib"
copy /y "..\dist\ventcontrol_1.1.jar" "%APP%\" >nul
xcopy /y /q "..\dist\lib\*.jar" "%APP%\lib\" >nul

echo [2/4] Buscando las librerias que necesita el programa...
if not "%~1"=="" (
  for %%J in (jcalendar-1.4.jar substance-5.2.jar commons-beanutils-1.8.0.jar commons-collections-2.1.1.jar commons-digester-2.1.jar commons-javaflow-20060411.jar commons-logging-1.1.1.jar groovy-all-2.0.1.jar iText-2.1.7.js2.jar jasperreports-javaflow-5.5.0.jar png-encoder-1.5.jar poi-3.7-20101029.jar servlet-api-2.4.jar log4j-1.2.15.jar jbarcodebean-1.2.0.jar jasperreports-5.5.0.jar) do (
    if not exist "%APP%\lib\%%J" (
      for /f "delims=" %%F in ('dir /s /b "%~1\%%J" 2^>nul') do (
        if not exist "%APP%\lib\%%J" copy /y "%%F" "%APP%\lib\" >nul
      )
    )
  )
)
set FALTAN=
for %%J in (postgresql-9.2-1002.jdbc4.jar beansbinding-1.2.1.jar jcalendar-1.4.jar substance-5.2.jar commons-beanutils-1.8.0.jar commons-collections-2.1.1.jar commons-digester-2.1.jar commons-javaflow-20060411.jar commons-logging-1.1.1.jar groovy-all-2.0.1.jar iText-2.1.7.js2.jar jasperreports-javaflow-5.5.0.jar png-encoder-1.5.jar poi-3.7-20101029.jar AbsoluteLayout.jar hibernate-jpa-2.1-api-1.0.0.Final.jar javax.persistence_2.1.0.v201304241213.jar servlet-api-2.4.jar log4j-1.2.15.jar jbarcodebean-1.2.0.jar jasperreports-5.5.0.jar org-apache-commons-logging.jar cglib-2.2.jar) do (
  if not exist "%APP%\lib\%%J" set FALTAN=!FALTAN! %%J
)
if defined FALTAN (
  echo   ERROR: faltan estas librerias: !FALTAN!
  echo   Vuelva a ejecutar indicando la carpeta donde estan, por ejemplo:
  echo   preparar_instalador.bat "D:\Users\USER\Documents\NetBeansProjects\t-system\jar"
  exit /b 1
)

echo [3/4] Revisando Java propio y estructura de la base...
if not exist "recursos\jre\bin\javaw.exe" (
  echo   ERROR: falta recursos\jre ^(Java 8 de 64 bits descomprimido, con la carpeta bin dentro^). Vea LEEME_INSTALADOR.txt.
  exit /b 1
)
if not exist "recursos\esquema_base.sql" (
  echo   ERROR: falta recursos\esquema_base.sql ^(volcado con pg_dump --schema-only^). Vea LEEME_INSTALADOR.txt.
  exit /b 1
)
if exist "recursos\postgresql\postgresql-installer.exe" (
  echo   Se incluira PostgreSQL en el instalador.
) else (
  echo   AVISO: no hay recursos\postgresql\postgresql-installer.exe: el instalador NO ofrecera instalar PostgreSQL.
)

echo [4/4] Compilando el instalador...
set ISCC=
if exist "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" set ISCC=%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe
if exist "%ProgramFiles%\Inno Setup 6\ISCC.exe" set ISCC=%ProgramFiles%\Inno Setup 6\ISCC.exe
if "%ISCC%"=="" (
  echo   Inno Setup 6 no esta instalado. Instalelo ^(jrsoftware.org^) y abra ventcontrol.iss, o vuelva a ejecutar este archivo.
  exit /b 1
)
"%ISCC%" ventcontrol.iss
if errorlevel 1 exit /b 1
echo.
echo Listo: el instalador esta en la carpeta "salida".
endlocal
