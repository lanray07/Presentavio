# Optional additional smoke test on a disposable 16 KiB x86_64 image with ARM translation.
param([string]$Serial='emulator-5592')
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1' -or [int](adb shell getconf PAGE_SIZE) -ne 16384){throw 'Dedicated 16 KiB emulator required'}
if((adb shell getprop ro.product.cpu.abilist) -notmatch 'arm64-v8a'){throw 'No ARM64 translation'}
$pkg='com.presentavio.studio'
$log='deliverables/android/translated-arm.log'
function Install-PracticeAbi([string]$Abi) {
    adb install -r --abi $Abi app/build/outputs/apk/debug/app-debug.apk
    if($LASTEXITCODE){throw "Cannot install $Abi app"}
    adb install -r --abi $Abi app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    if($LASTEXITCODE){throw "Cannot install $Abi tests"}
    if(!(adb shell dumpsys package $pkg|Select-String "primaryCpuAbi=$Abi")){throw "Android did not select $Abi"}
}
try {
    Install-PracticeAbi 'arm64-v8a'
    adb shell am instrument -w -e expectedPageBytes 16384 -e class com.presentavio.RecognitionTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> $log
    Get-Content $log -First 8
    adb logcat -d -s PresentavioASR:I | Select-String 'runtimePageBytes=|durationMs=|follow offsets=' |
        Select-Object -Last 3 | ForEach-Object { $_.Line } | Set-Content deliverables/android/translated-asr.log
    if(!(Select-String -SimpleMatch 'OK (1 test)' $log)){throw 'ARM64 translated decode failed'}
} finally {
    Install-PracticeAbi 'x86_64'
}
