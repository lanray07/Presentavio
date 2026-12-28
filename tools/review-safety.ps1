# Exercises the review UI and intercepts recognizer intents on a disposable AVD.
param([string]$Serial='emulator-5592')
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Dedicated emulator required'}
if(adb shell run-as com.presentavio.studio ls files | Select-String '\.pending$'){throw 'Recording pending'}
$log='deliverables/android/review-safety.log'
adb shell am instrument -w -e class com.presentavio.ReviewSafetyTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> $log
if(!(Select-String -SimpleMatch 'OK (2 tests)' $log)){throw "Check $log"}
Get-Content $log -Tail 4
