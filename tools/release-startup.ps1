# Use locally test-signed release APKs on a dedicated userdebug emulator only.
param([string]$Serial='emulator-5590')
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
$pkg='com.presentavio.studio'
if((adb shell getprop ro.boot.qemu).Trim() -ne '1' -or (adb shell getprop ro.debuggable).Trim() -ne '1' -or [int](adb shell getconf PAGE_SIZE) -ne 4096){throw 'Use a disposable 4 KiB userdebug emulator'}
$debug='app/build/outputs/apk/debug/app-debug.apk'
foreach($file in $debug,'.work/current-test.apk','.work/previous-test.apk'){
 if(!(Test-Path $file)){throw "Missing $file"}
}
try {
 # Reverse the debug run order to reduce systematic bias from emulator startup.
 foreach($tag in 'current','previous'){
    adb install --no-incremental -r -d ".work/$tag-test.apk"
    if($LASTEXITCODE){throw "Install failed for $tag"}
    $profile=adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE -n "$pkg/androidx.profileinstaller.ProfileInstallReceiver"
    $profile
    if(!($profile -match 'result=1\b')){throw 'ProfileInstaller failed'}
    adb shell am force-stop $pkg
    $compile=adb shell cmd package compile -f -m speed-profile $pkg
    $compile
    if(!($compile -match 'Success')){throw 'Profile compilation failed'}
    adb shell pm art dump $pkg | Select-String 'status=speed-profile' | Select-Object -First 2
    adb shell am start -S -W -n "$pkg/com.presentavio.MainActivity"
    Start-Sleep -Seconds 8
    ./tools/startup.ps1 -Serial $Serial -Tag $tag
    if($tag -eq 'current'){
        adb logcat -d -s ActivityTaskManager:I | Select-String 'Fully drawn com.presentavio.studio' |
            Select-Object -Last 6 | ForEach-Object { $_.Line } | Set-Content .work/startup-drawn-current.log
    }
 }
} finally {
 adb install --no-incremental -r -d $debug
 if($LASTEXITCODE){throw 'Restore debug APK on test emulator'}
}
