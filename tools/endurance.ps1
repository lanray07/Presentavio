param([string]$Serial='emulator-5590',[ValidateRange(30,7200)][int]$Seconds=120)
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Disposable emulator required'}
$pkg='com.presentavio.studio'
$old=(adb shell dumpsys package $pkg | Select-String 'android.permission.RECORD_AUDIO: granted=true')
$log=".work/endurance-$Serial.log"
try {
    adb shell pm grant $pkg android.permission.RECORD_AUDIO
    adb shell am instrument -w -e mutedEmulator yes -e durationSeconds $Seconds -e class com.presentavio.EnduranceTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> $log
    if(!(Select-String -SimpleMatch 'OK (1 test)' $log)){throw "See $log"}
    adb logcat -d -s PresentavioEndurance:I | Select-String 'durationMs=' | Select-Object -Last 1 >> $log
    Get-Content $log -Tail 5
} finally {
    if(!$old){adb shell pm revoke $pkg android.permission.RECORD_AUDIO}
}
