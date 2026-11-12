@echo off
title DentaGest - Systeme de Gestion de Cabinet Dentaire
set "JAVA_HOME=C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\jbr"
set "MVN_CMD=C:\Users\ayoub\.vscode\extensions\oracle.oracle-java-27.0.0\nbcode\java\maven\bin\mvn.cmd"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo ============================================================================
echo   Lancement de DentaGest (Java 21/25 LTS - Swing / JFreeChart / PDFBox)
echo ============================================================================
call "%MVN_CMD%" exec:java
pause
