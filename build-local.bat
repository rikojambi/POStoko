@echo off
setlocal
set "JAVA_HOME=C:\Users\ACER\AppData\Local\Temp\opencode\jdk-21.0.13.1+2"
set "MVN_HOME=C:\Users\ACER\AppData\Local\Temp\opencode\apache-maven-3.9.9"
set "PATH=%JAVA_HOME%\bin;%MVN_HOME%\bin;%PATH%"

echo ============================================
echo  UMKM SmartPOS - build lokal
echo  Java: %JAVA_HOME%
echo  Maven: %MVN_HOME%
echo ============================================

call mvn -B %*
endlocal
