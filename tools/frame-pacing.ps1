param([string]$Serial='emulator-5590',[ValidateSet('before','after')] [string]$Tag='after')
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Dedicated emulator required'}
$version=(adb shell dumpsys package com.presentavio.studio | Select-String 'versionName=' | Select-Object -First 1).Line.Trim()
$log=".work/frames-$Tag.log"
adb shell am instrument -w -e pacing yes -e class com.presentavio.FramePacingTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> $log
if(!(Select-String -SimpleMatch 'OK (1 test)' $log)){throw "Check $log"}
$version | Add-Content $log
adb logcat -d -s PresentavioFrames:I | Select-Object -Last 4 | Add-Content $log
Get-Content $log -Tail 5
