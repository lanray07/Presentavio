. ./env.ps1
$ErrorActionPreference='Stop'
./tools/package.ps1
python tools/native_check.py deliverables/android/Presentavio-release-unsigned.apk > deliverables/android/native-check.txt
if($LASTEXITCODE){throw 'Native library check failed'}
& "$env:ANDROID_HOME/build-tools/36.0.0/zipalign.exe" -c -P 16 4 deliverables/android/Presentavio-release-unsigned.apk
"zipalign exit $LASTEXITCODE" >> deliverables/android/native-check.txt
if($LASTEXITCODE){throw 'ZIP alignment failed'}
python tools/check_distribution.py
if($LASTEXITCODE){throw 'Check draft listings and release package'}
