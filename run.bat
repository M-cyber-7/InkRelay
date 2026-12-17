@echo off
setlocal
set "JAR=%~dp0dist\virtual-tablet-server.jar"
if not exist "%JAR%" set "JAR=%~dp0host-server\target\virtual-tablet-server-1.0-SNAPSHOT.jar"
if not exist "%JAR%" set "JAR=%~dp0host-server\build\libs\virtual-tablet-server-1.0-SNAPSHOT.jar"
if not exist "%JAR%" (
    echo Host JAR missing. Build host-server with Maven or Gradle. See README.md.
    exit /b 1
)
java --enable-native-access=ALL-UNNAMED -jar "%JAR%" %*
exit /b %errorlevel%
