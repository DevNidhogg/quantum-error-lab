@echo off
cd /d "%~dp0"
if not exist build mkdir build
if not exist dist mkdir dist
javac --release 17 -d build src\main\java\*.java
if errorlevel 1 goto fail
jar --create --file dist\app.jar --main-class Main -C build . -C src\main\resources .
if errorlevel 1 goto fail
echo Build complete.
exit /b 0
:fail
echo Build failed. Install JDK 17 or later.
pause
exit /b 1
