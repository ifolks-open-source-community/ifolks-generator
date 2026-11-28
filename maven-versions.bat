@echo off
set "NEW_VERSION=%~1"
if "%NEW_VERSION%"=="" set /p "NEW_VERSION=Enter new version [e.g. 1.6.0 or 1.7.0-SNAPSHOT]: "

if "%NEW_VERSION%"=="" (
    echo No version entered. Aborting.
    if "%~1"=="" pause
    exit /b 1
)

echo.
echo ========================================================
echo Updating Maven POMs across all modules to %NEW_VERSION%...
echo ========================================================
call mvn versions:set -DnewVersion=%NEW_VERSION% -DgenerateBackupPoms=false

echo.
echo ========================================================
echo Synchronizing skeleton templates with generator version...
echo ========================================================
powershell -NoProfile -Command "$utf8 = New-Object System.Text.UTF8Encoding($false); $path = (Resolve-Path 'generator-rest-skeletons\src\main\resources\root\pom.xml.vm').Path; $content = [System.IO.File]::ReadAllText($path, $utf8); $updated = $content -replace '<ifolks\.generator\.version>.*?</ifolks\.generator\.version>', '<ifolks.generator.version>%NEW_VERSION%</ifolks.generator.version>'; [System.IO.File]::WriteAllText($path, $updated, $utf8)"

if /i "%NEW_VERSION:~-9%"=="-SNAPSHOT" (
    echo.
    echo Skipping README.md download URL update for SNAPSHOT version ^(%NEW_VERSION%^).
) else (
    echo.
    echo ========================================================
    echo Updating README.md download URL to %NEW_VERSION%...
    echo ========================================================
    powershell -NoProfile -Command "$utf8 = New-Object System.Text.UTF8Encoding($false); $path = (Resolve-Path 'README.md').Path; $content = [System.IO.File]::ReadAllText($path, $utf8); $updated = $content -replace 'generator-bash-[0-9A-Za-z.\-]+-bin\.zip', 'generator-bash-%NEW_VERSION%-bin.zip'; $updated = $updated -replace '(https://repo1\.maven\.org/maven2/org/ifolks/generator/generator-bash/)[0-9A-Za-z.\-]+(/generator-bash-)', '${1}%NEW_VERSION%${2}'; [System.IO.File]::WriteAllText($path, $updated, $utf8)"
)

echo.
echo ========================================================
echo Version successfully updated to %NEW_VERSION%!
echo ========================================================
if "%~1"=="" pause
