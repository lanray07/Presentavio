param([string]$Serial='emulator-5590',[int]$PageBytes=4096)
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if([int](adb shell getconf PAGE_SIZE) -ne $PageBytes){throw "Unexpected emulator page size"}
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){ throw 'Dedicated emulator required' }
adb install -r app/build/outputs/apk/debug/app-debug.apk
if($LASTEXITCODE){throw 'App install failed'}
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if($LASTEXITCODE){throw 'Test install failed'}
adb shell cmd connectivity airplane-mode enable
adb shell settings get global airplane_mode_on > deliverables/android/airplane.log
$before=./tools/uid-traffic.ps1 -Serial $Serial
$runner='com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner'
adb shell am instrument -w -e class com.presentavio.StoreDeviceTest $runner *> .work/store-device.log
if($LASTEXITCODE -or !(Select-String 'OK \(9 tests\)' .work/store-device.log)){
 throw 'Amazon callback checks failed. See .work/store-device.log'
}
./tools/reminder-test.ps1 -Serial $Serial
adb shell pm grant com.presentavio.studio android.permission.RECORD_AUDIO
try {
 adb shell am instrument -w -e mutedEmulator yes -e class com.presentavio.FocusDeviceTest $runner *> .work/focus-device.log
 if($LASTEXITCODE -or !(Select-String 'OK \(2 tests\)' .work/focus-device.log)){
  throw 'Audio focus checks failed. See .work/focus-device.log'
 }
 adb shell am instrument -w -e expectedPageBytes $PageBytes -e mutedEmulator yes -e class 'com.presentavio.StudioTest#navigation,com.presentavio.StudioTest#recordsAndAudio,com.presentavio.PracticeTest,com.presentavio.RecognitionTest,com.presentavio.AdvancedTest,com.presentavio.SessionDeviceTest,com.presentavio.RecoveryDeviceTest' com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> deliverables/android/final-device.log
}finally{
 adb shell pm revoke com.presentavio.studio android.permission.RECORD_AUDIO
}
Get-Content deliverables/android/final-device.log -First 15
$after=./tools/uid-traffic.ps1 -Serial $Serial
@{before=$before;after=$after} | ConvertTo-Json | Set-Content deliverables/android/uid-traffic.json
if($before.rxBytes -ne $after.rxBytes -or $before.txBytes -ne $after.txBytes){
 throw 'App UID traffic changed during offline instrumentation'
}
adb exec-out run-as com.presentavio.studio cat files/report.pdf > deliverables/REHEARSAL_PERFORMANCE.pdf
adb shell am start -W -n com.presentavio.studio/com.presentavio.MainActivity > deliverables/android/launch.log
Start-Sleep -Seconds 3
adb shell dumpsys meminfo com.presentavio.studio > deliverables/android/memory.log
adb shell dumpsys gfxinfo com.presentavio.studio > deliverables/android/rendering.log

if(!(Select-String -SimpleMatch 'OK (17 tests)' deliverables/android/final-device.log)){
 throw 'Missing instrumentation results or failed test. See deliverables/android/final-device.log'
}

adb shell getconf PAGE_SIZE > deliverables/android/page-size.log
adb logcat -d -s PresentavioQA:I | Select-String 'twoHourRecoveryMs=' | Select-Object -Last 1 > deliverables/android/recovery.log
adb logcat -d -s PresentavioASR:I > .work/asr-final.log
adb exec-out run-as com.presentavio.studio tar -cf - -C files examples > .work/examples.tar
tar -xf .work/examples.tar -C deliverables
if($LASTEXITCODE){throw 'Missing report examples'}
