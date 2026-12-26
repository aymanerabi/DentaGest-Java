@echo off
setlocal
title DentaGest - Systeme de Gestion de Cabinet Dentaire

cd /d "%~dp0"

set "JAVA_HOME="
set "MVN_CMD="

if exist "%USERPROFILE%\.vscode\extensions\redhat.java-1.59.0-win32-x64\jre\25.0.5.1-win32-x86_64\bin\java.exe" (
    set "JAVA_HOME=%USERPROFILE%\.vscode\extensions\redhat.java-1.59.0-win32-x64\jre\25.0.5.1-win32-x86_64"
)
if not defined JAVA_HOME if exist "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\jbr\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\jbr"
)
if not defined JAVA_HOME if exist "C:\Program Files\Java\jdk-25\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-25"
)
if not defined JAVA_HOME if exist "C:\Program Files\Java\jdk-21\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-21"
)

if exist "%USERPROFILE%\.vscode\extensions\oracle.oracle-java-27.0.1\nbcode\java\maven\bin\mvn.cmd" (
    set "MVN_CMD=%USERPROFILE%\.vscode\extensions\oracle.oracle-java-27.0.1\nbcode\java\maven\bin\mvn.cmd"
)
if not defined MVN_CMD if exist "%USERPROFILE%\.vscode\extensions\oracle.oracle-java-27.0.0\nbcode\java\maven\bin\mvn.cmd" (
    set "MVN_CMD=%USERPROFILE%\.vscode\extensions\oracle.oracle-java-27.0.0\nbcode\java\maven\bin\mvn.cmd"
)

if not defined JAVA_HOME (
    echo [ERREUR] Aucun JDK Java 21/25 trouve.
    echo Installez un JDK 21 ou 25 puis relancez ce fichier.
    pause
    exit /b 1
)

set "PATH=%JAVA_HOME%\bin;%PATH%"

if not defined MVN_CMD (
    where mvn.cmd >nul 2>&1
    if not errorlevel 1 set "MVN_CMD=mvn.cmd"
)
if not defined MVN_CMD (
    echo [ERREUR] Maven est introuvable.
    echo Installez Maven ou ouvrez ce projet depuis VS Code avec Java.
    pause
    exit /b 1
)

echo ================================================================================
echo   Lancement de DentaGest (Java 21/25 LTS - Swing / JFreeChart / PDFBox)
echo ================================================================================
echo   Java  : %JAVA_HOME%
echo   Maven : %MVN_CMD%
echo   Projet: %CD%
echo ================================================================================

call "%MVN_CMD%" compile exec:java
set "EXIT_CODE=%ERRORLEVEL%"
if not "%EXIT_CODE%"=="0" (
    echo.
    echo [ERREUR] DentaGest s'est termine avec le code %EXIT_CODE%.
)
pause
exit /b %EXIT_CODE%
