$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL="emulator-5590"
foreach($check in 'check_catalog','check_migrations'){
    python "tools/$check.py"
    if($LASTEXITCODE){throw "Failed $check"}
}
./tools/device.ps1
python tools/check_reports.py
if($LASTEXITCODE){throw 'Inspect reports'}
./tools/large-font.ps1
./tools/capture.ps1
python tools/check_release_assets.py
if($LASTEXITCODE){throw 'Inspect captures'}
