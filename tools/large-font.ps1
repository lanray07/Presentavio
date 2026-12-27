param([string]$Serial='emulator-5590')
# Run only on the disposable test AVD. Restore the prior font scale on every exit.
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Dedicated emulator required'}
$old=(adb shell settings get system font_scale).Trim()
if($old -notmatch '^(null|[0-9]+(\.[0-9]+)?)$'){throw 'Cannot determine original font size'}
$log='deliverables/android/font-scale.log'
try {
    adb shell settings put system font_scale 2.0
    Start-Sleep -Seconds 3
    if((adb shell settings get system font_scale).Trim() -ne '2.0'){throw 'Font scale did not change'}
    adb shell am instrument -w -e class 'com.presentavio.SessionDeviceTest#headingAndSwitch,com.presentavio.SessionDeviceTest#readerControlsAndLongScript' com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> $log
    if(!(Select-String -SimpleMatch 'OK (2 tests)' $log)){throw "See $log"}
} finally {
    if($old -eq 'null'){adb shell settings delete system font_scale}
    else{adb shell settings put system font_scale $old}
    if((adb shell settings get system font_scale).Trim() -ne $old){throw 'Check emulator font size'}
}
