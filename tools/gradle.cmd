@echo off
setlocal

rem Use JAVA_HOME when it points at a JDK. Otherwise look for this machine's
rem Zulu 21 installation under D:\JAVA, since Java is not on PATH here.
set "JDK_HOME=%JAVA_HOME%"
if not defined JDK_HOME goto find_jdk
if not exist "%JDK_HOME%\bin\java.exe" goto find_jdk
goto run

:find_jdk
for /d %%D in ("D:\JAVA\zulu21*") do (
    if exist "%%D\bin\java.exe" set "JDK_HOME=%%D"
)

:run
if not defined JDK_HOME (
    echo JDK 21 was not found. Set JAVA_HOME to a JDK 21 installation. 1>&2
    exit /b 1
)

set "JAVA_HOME=%JDK_HOME%"
call "%~dp0..\gradlew.bat" %*
exit /b %ERRORLEVEL%
