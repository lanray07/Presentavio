. ./env.ps1
$ErrorActionPreference='Stop'
Copy-Item app/build/legacy32/outputs/apk/release/app-release-unsigned.apk deliverables/android/Presentavio-legacy32-unsigned.apk -Force
Copy-Item app/build/outputs/apk/debug/app-debug.apk deliverables/android/Presentavio-debug.apk -Force
Copy-Item app/build/outputs/apk/release/app-release-unsigned.apk deliverables/android/Presentavio-release-unsigned.apk -Force
Copy-Item app/build/test-results/testDebugUnitTest/*.xml deliverables/android/ -Force
& "$env:ANDROID_HOME/build-tools/36.0.0/apksigner.bat" verify --verbose deliverables/android/Presentavio-debug.apk *> deliverables/android/signature.log
if($LASTEXITCODE){throw 'Invalid debug signature'}
& "$env:ANDROID_HOME/build-tools/36.0.0/aapt.exe" dump badging deliverables/android/Presentavio-release-unsigned.apk *> deliverables/android/manifest.log
if($LASTEXITCODE -or (Select-String 'android.permission.INTERNET' deliverables/android/manifest.log)){throw 'Review release manifest'}
python tools/audit.py
if($LASTEXITCODE){throw 'APK or asset audit failed'}
