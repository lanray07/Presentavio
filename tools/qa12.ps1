. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL="emulator-5590"
./tools/device.ps1
python tools/check_reports.py
if($LASTEXITCODE){throw 'Inspect reports'}
./tools/capture.ps1
python tools/check_release_assets.py
if($LASTEXITCODE){throw 'Inspect captures'}
