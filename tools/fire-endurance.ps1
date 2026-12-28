# Run only on an explicitly authorized KFTRWI in a private location.
# The recording stays in the test app's private storage and is deleted before uninstall.
param(
    [Parameter(Mandatory)][string]$Serial,
    [Parameter(Mandatory)][switch]$MicrophoneAuthorized,
    [ValidateSet(30,7200)][int]$Seconds=7200
)
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if(!$MicrophoneAuthorized -or (adb shell getprop ro.product.manufacturer).Trim() -ne 'Amazon' -or
    (adb shell getprop ro.product.model).Trim() -ne 'KFTRWI'){throw 'Expected an approved Fire tablet'}
if(!(adb shell dumpsys power | Select-String 'mWakefulness=Awake')){throw 'Tablet asleep'}
if(!(adb shell dumpsys battery | Select-String 'powered: true')){throw 'Connect power before recording'}
$pkg='com.presentavio.studio'
$test="$pkg.test"
function Assert-CleanTablet {
    $packages=adb shell pm list packages com.presentavio
    if($LASTEXITCODE -or ($packages | Select-String '^package:com\.presentavio\.')){
        throw 'Unable to verify an empty test installation. Leave existing apps untouched.'
    }
}
Assert-CleanTablet
$apk='app/build/outputs/apk/debug/app-debug.apk'
$hash=(Get-FileHash $apk).Hash.ToLowerInvariant()
$log=".work/fire-recording-$Seconds.log"
$installed=@()
try {
    foreach($item in @(@($pkg,$apk),@($test,'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'))){
        $out=adb install --no-incremental $item[1]
        if($LASTEXITCODE -or !($out -match 'Success')){throw "Install failed: $out"}
        $installed+=$item[0]
    }
    $version=(adb shell dumpsys package $pkg | Select-String 'versionName=' | Select-Object -First 1).Line.Trim()
    $path=(adb shell pm path $pkg | Select-Object -First 1) -replace '^package:',''
    if((adb shell sha256sum $path).Split(' ')[0] -ne $hash){throw 'Installed APK hash mismatch'}
    $sdk=(adb shell getprop ro.build.version.sdk).Trim()
    # Fire OS 7 does not ship getconf. Read only the shell's own page-size field.
    $size=adb shell "grep -m 1 KernelPageSize /proc/self/smaps"
    if($size -notmatch 'KernelPageSize:\s+(\d+) kB'){throw 'Cannot verify device page size'}
    $page=[int]$Matches[1] * 1024
    @($version,"apkSha256=$hash","sdk=$sdk","pageBytes=$page") | Set-Content $log
    adb shell pm grant $pkg android.permission.RECORD_AUDIO
    if($LASTEXITCODE){throw 'Unable to grant microphone to the temporary app'}
    adb shell am instrument -w -r -e physicalMicrophone authorized -e durationSeconds $Seconds -e class com.presentavio.EnduranceTest "$test/androidx.test.runner.AndroidJUnitRunner" |
        ForEach-Object { Add-Content -LiteralPath $log -Value $_ }
    if($LASTEXITCODE -or !(Select-String 'OK \(1 test\)' $log) -or !(Select-String 'capture=durationMs=' $log)){throw "Check $log"}
    if((adb shell sha256sum $path).Split(' ')[0] -ne $hash){throw 'APK changed during recording'}
    'Verified installed APK after capture' | Add-Content $log
} finally {
    foreach($name in $test,$pkg){
        if($installed -contains $name){adb uninstall $name}
    }
    Assert-CleanTablet
    if(Test-Path $log){'Cleanup verified' | Add-Content $log}
    'Cleanup verified'
}
if($Seconds -eq 7200){
    python tools/recording_evidence.py --fire-log $log
    if($LASTEXITCODE){throw 'Check physical capture evidence'}
    Copy-Item $log deliverables/android/endurance-2h.log
    Copy-Item verification/recording-2h.json deliverables/recording-2h.json
}
