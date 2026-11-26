@echo off
setlocal EnableDelayedExpansion

set "APP_DIR=%~dp0"
set "JAR=%APP_DIR%umkm-smartpos.jar"

if not exist "%JAR%" (
    echo [ERROR] Berkas umkm-smartpos.jar tidak ditemukan di folder ini.
    exit /b 1
)

where java >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Java 21 atau lebih baru tidak ditemukan di PATH.
    echo Pasang JDK/JRE 21, lalu jalankan ulang SmartPOS.bat.
    exit /b 1
)

for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VER=%%V"
set "JAVA_VER=!JAVA_VER:"=!"
for /f "delims=." %%M in ("!JAVA_VER!") do set "JAVA_MAJOR=%%M"

if not defined JAVA_MAJOR (
    echo [ERROR] Versi Java tidak dapat dibaca.
    exit /b 1
)
if !JAVA_MAJOR! LSS 21 (
    echo [ERROR] Aplikasi memerlukan Java 21 atau lebih baru. Versi terdeteksi: !JAVA_VER!
    exit /b 1
)

for %%J in (java.exe) do set "JAVA_EXE=%%~$PATH:J"
if not defined JAVA_EXE (
    echo [ERROR] Lokasi java.exe tidak dapat ditentukan.
    exit /b 1
)
set "JAVA_CMD=!JAVA_EXE!"
set "JAVAW_EXE=!JAVA_EXE:java.exe=javaw.exe!"
if exist "!JAVAW_EXE!" set "JAVA_CMD=!JAVAW_EXE!"

set "JVM_ARGS=-Dfile.encoding=UTF-8"
if defined SMARTPOS_JVM_ARGS set "JVM_ARGS=!JVM_ARGS! !SMARTPOS_JVM_ARGS!"

start "UMKM SmartPOS" "!JAVA_CMD!" !JVM_ARGS! -jar "!JAR!" %*
