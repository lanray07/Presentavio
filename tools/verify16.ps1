# Requires a dedicated, muted API 36 AVD and generated synthetic fixture.
param([string]$Serial='emulator-5592',[int]$Seconds=120)
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Use a disposable emulator'}
if([int](adb shell getconf PAGE_SIZE) -ne 16384){throw '16 KiB runtime required'}
./tools/device.ps1 -Serial $Serial -PageBytes 16384
if(!(Select-String 'runtimePageBytes=16384' .work/asr-final.log)){throw 'Missing process-level page size evidence'}
python tools/check_reports.py
if($LASTEXITCODE){throw 'Report validation failed'}
./tools/large-font.ps1 -Serial $Serial
./tools/endurance.ps1 -Serial $Serial -Seconds $Seconds
./tools/pack-tests.ps1 -Serial $Serial *> .work/pack14.log
Copy-Item .work/pack14.log deliverables/android/pack-tests.log
Copy-Item .work/asr-final.log deliverables/android/asr.log
Copy-Item ".work/endurance-$Serial.log" deliverables/android/endurance.log
