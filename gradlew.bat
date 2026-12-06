@if "%DEBUG%" == "" @echo off
@rem Gradle wrapper for NTM Cyberpunk (Minecraft 1.7.10 / Forge)
setlocal
set DIRNAME=%~dp0
if "%DIRNAME%" == "" set DIRNAME=.
set APP_HOME=%DIRNAME%
if defined JAVA_HOME goto findJavaFromJavaHome
java -version >nul 2>&1
if %ERRORLEVEL% equ 0 set JAVA_EXE=java.exe
if %ERRORLEVEL% equ 0 goto execute
echo.
echo ERROR: JAVA_HOME is not set and no 'java' command found.
echo Please install JDK 8 and try again.
goto fail
:findJavaFromJavaHome
set JAVA_HOME=%JAVA_HOME:"=%
set JAVA_EXE=%JAVA_HOME%\bin\java.exe
if exist "%JAVA_EXE%" goto execute
echo.
echo ERROR: JAVA_HOME points to invalid directory: %JAVA_HOME%
goto fail
:execute
set CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
"%JAVA_EXE%" "-Dorg.gradle.appname=gradlew" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
if %ERRORLEVEL% equ 0 goto mainEnd
:fail
exit /b 1
:mainEnd
endlocal