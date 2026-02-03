@echo off
echo Starting JavaFX Steganography App...
cd "javafx-steganography"

if exist "target\javafx-steganography-1.0.0.jar" (
    echo Launching Standalone JAR...
    java -jar target\javafx-steganography-1.0.0.jar
) else (
    echo JAR not found, falling back to Maven...
    "..\tools\maven_dload\apache-maven-3.9.6\bin\mvn.cmd" clean javafx:run
)
pause
