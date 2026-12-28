param([string]$Serial='emulator-5590')
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Disposable emulator required'}
$log='deliverables/android/layout.log'
$rotation=(adb shell wm user-rotation).Trim()
if($rotation -notmatch '^(free|lock [0-3])$'){throw 'Unknown emulator rotation'}
try {
    adb shell am instrument -w -e class com.presentavio.LayoutDeviceTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> $log
    if(!(Select-String -SimpleMatch 'OK (5 tests)' $log)){throw "Check $log"}
    adb logcat -d -s PresentavioLayout:I | Select-Object -Last 4 | Add-Content $log
} finally {
    if((adb shell wm user-rotation).Trim() -ne $rotation){
        adb shell wm user-rotation $rotation
    }
}
