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
./tools/capture.ps1
python tools/check_shots.py
if($LASTEXITCODE){throw 'Inspect screenshots'}
if((Get-Item .work/redo.txt).Length){
    ./tools/recapture.ps1
    ./tools/screens.ps1
}
python tools/check_release_assets.py
if($LASTEXITCODE){throw 'Inspect captures'}
