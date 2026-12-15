@echo off
setlocal
rem Emulator only. The staging proxy serves both /api/ and /catalog/.
set "USER_ANDROID=%USERPROFILE%\.android"
if defined ANDROID_USER_HOME set "USER_ANDROID=%ANDROID_USER_HOME%"
if not exist "%USER_ANDROID%\debug.keystore" (
    echo An existing Android debug keystore is required.
    exit /b 1
)
pushd "%~dp0.." || exit /b 1
call gradlew.bat --offline --no-daemon --max-workers=1 ^
    -Pkotlin.compiler.execution.strategy=in-process ^
    -PfoodexpressApiBaseUrl=http://10.0.2.2:15174/api/ ^
    -PdriverCatalogPort=15174 -PdriverOfflineStaging=true :driver-app:assembleDebug :driver-app:testDebugUnitTest
set "BUILD_RESULT=%ERRORLEVEL%"
popd
if not "%BUILD_RESULT%"=="0" exit /b %BUILD_RESULT%

rem Preserve this APK even after building a default Debug APK for another server.
set "OUT=%~dp0build\outputs\apk"
if not exist "%OUT%\staging" mkdir "%OUT%\staging" || exit /b 1
copy /Y "%OUT%\debug\driver-app-debug.apk" "%OUT%\staging\driver-cp2-debug.apk" >nul || exit /b 1
echo Driver staging APK: %OUT%\staging\driver-cp2-debug.apk
certutil -hashfile "%OUT%\staging\driver-cp2-debug.apk" SHA256
