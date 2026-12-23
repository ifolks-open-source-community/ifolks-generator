@REM ----------------------------------------------------------------------------
@REM bat file to execute generator-bash
@REM ----------------------------------------------------------------------------

@echo off
setlocal enabledelayedexpansion

set "IGEN_RUNNABLE_JAR=%IGEN_HOME%\boot\*"
set "IGEN_LIB=%IGEN_HOME%\lib"
set "IGEN_CLASSPATH=%IGEN_RUNNABLE_JAR%;%IGEN_LIB%\*"

set "RUNNABLE_CLASS=org.ifolks.generator.bash.launcher.MainLauncher"

echo current directory : %CD%
echo generator home : %IGEN_HOME%

@REM ==== START VALIDATION ====
if not "%JAVA_HOME%" == "" goto OK_JAVA_HOME

echo.
echo ERROR: JAVA_HOME not found in your environment.
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation
echo.
goto ERROR

:OK_JAVA_HOME
if exist "%JAVA_HOME%\bin\java.exe" goto CHECK_JAVA_HOME

echo.
echo ERROR: JAVA_HOME is set to an invalid directory.
echo JAVA_HOME = %JAVA_HOME%
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation
echo.
goto ERROR

:CHECK_JAVA_HOME
if not "%IGEN_HOME%"=="" goto OK_IGEN_HOME

echo.
echo ERROR: IGEN_HOME not found in your environment.
echo Please set the IGEN_HOME variable in your environment to match the
echo location of iFolks generator installation
echo.
goto ERROR

:OK_IGEN_HOME
if exist "%IGEN_HOME%\bin\igen.bat" goto CHECK_IGEN_HOME

echo.
echo ERROR: IGEN_HOME is set to an invalid directory.
echo IGEN_HOME = %IGEN_HOME%
echo Please set the IGEN_HOME variable in your environment to match the
echo location of iFolks generator installation
echo.
goto ERROR

@REM ==== END VALIDATION ====
:CHECK_IGEN_HOME

@REM ==== START COMMAND LINE ARGS ====
set "IGEN_CMD=%~1"
shift
set "IGEN_EXTRA_ARGS="
:PARSE_ARGS
if "%~1"=="" goto RUN
set "IGEN_EXTRA_ARGS=!IGEN_EXTRA_ARGS! "%~1""
shift
goto PARSE_ARGS
@REM ==== END COMMAND LINE ARGS ====

:RUN
echo start IGEN
"%JAVA_HOME%\bin\java" -classpath "%IGEN_CLASSPATH%" %RUNNABLE_CLASS% "%IGEN_CMD%" "%CD%"!IGEN_EXTRA_ARGS!
set "IGEN_EXIT_CODE=%ERRORLEVEL%"
echo end IGEN
goto END

:ERROR
echo FAILED
set "IGEN_EXIT_CODE=1"

:END
echo END
endlocal & exit /b %IGEN_EXIT_CODE%
