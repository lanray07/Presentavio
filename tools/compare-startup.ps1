# Matched profiles on a dedicated userdebug AVD. Use disposable test-key copies only.
param([string]$Serial='emulator-5590')
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
$pkg='com.presentavio.studio'
if((adb shell getprop ro.boot.qemu).Trim() -ne '1' -or (adb shell getprop ro.debuggable).Trim() -ne '1' -or [int](adb shell getconf PAGE_SIZE) -ne 4096){throw 'Use a disposable 4 KiB userdebug emulator'}
$debug='app/build/outputs/apk/debug/app-debug.apk'
$apk=@{'1.2.1'='.work/previous-test.apk';'1.2.2'='.work/current-expanded.apk';'1.2.3'='.work/new16.apk'}
foreach($file in @($debug)+@($apk.Values)){if(!(Test-Path $file)){throw "Missing $file"}}
if(adb shell run-as $pkg ls files | Select-String '\.pending$'){throw 'Recording or recovery pending'}
try {
    $index=0
    foreach($version in '1.2.1','1.2.2','1.2.3','1.2.3','1.2.2','1.2.1'){
        $index++
        $tag="pair-$index"
        adb install --no-incremental -r -d $apk[$version]
        if($LASTEXITCODE){throw "Install failed for $version"}
        $profile=adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE -n "$pkg/androidx.profileinstaller.ProfileInstallReceiver"
        if(!($profile -match 'result=1\b')){throw "Profile install failed for $version"}
        adb shell am force-stop $pkg
        $compile=adb shell cmd package compile -f -m speed-profile $pkg
        if(!($compile -match 'Success')){throw 'Profile compilation failed'}
        $status=adb shell pm art dump $pkg | Select-String 'status=speed-profile'
        if(!$status){throw 'Android did not confirm compilation'}
        $status | Select-Object -First 1
        adb shell am start -S -W -n "$pkg/com.presentavio.MainActivity"
        Start-Sleep -Seconds 8
        ./tools/startup.ps1 -Serial $Serial -Tag $tag -Count 4
        if($version -ne '1.2.1'){
            adb logcat -d -s ActivityTaskManager:I | Select-String 'Fully drawn com.presentavio.studio' |
                Select-Object -Last 4 | ForEach-Object { $_.Line } | Set-Content ".work/startup-drawn-$tag.log"
        }
    }
} finally {
    adb install --no-incremental -r -d $debug
    if($LASTEXITCODE){throw 'Restore debug APK on test emulator'}
}
python tools/compare_startup.py
if($LASTEXITCODE){throw 'Timing evidence invalid'}
