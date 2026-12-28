# Run on the dedicated Windows AVD launched with -no-audio. No other instrumentation
# may run on this AVD until the recording has finished and the evidence is saved.
param([string]$Serial='emulator-5590')
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Dedicated emulator required'}
$port=$Serial -replace '^emulator-',''
if($port -notmatch '^\d+$'){throw 'Expected a local emulator port'}
$emulator=Get-CimInstance Win32_Process -Filter "Name like 'qemu-system%'" |
    Where-Object { $_.CommandLine -match "-port $port\b" -and $_.CommandLine -match '-no-audio\b' }
if(!$emulator){throw 'Launch the test emulator with -no-audio'}
$pkg='com.presentavio.studio'
if(adb shell run-as $pkg ls files | Select-String '\.(pending|wav)$'){throw 'Use an empty test library'}
$apk='app/build/outputs/apk/debug/app-debug.apk'
foreach($file in $apk,'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'){
    adb install --no-incremental -r $file
    if($LASTEXITCODE){throw "Installation failed: $file"}
}
$version=(adb shell dumpsys package $pkg | Select-String 'versionName=' | Select-Object -First 1).Line.Split('=')[-1].Trim()
$pages=[int](adb shell getconf PAGE_SIZE)
$path=(adb shell pm path $pkg | Select-Object -First 1) -replace '^package:',''
$hash=(Get-FileHash $apk).Hash.ToLowerInvariant()
if((adb shell sha256sum $path).Split(' ')[0] -ne $hash){throw 'Installed APK hash mismatch'}
[DateTimeOffset]::Now.ToString('o') | Set-Content .work/start7200.txt
$watch=Start-Job -ArgumentList $PWD.Path,$Serial -ScriptBlock {
    param($root,$device)
    Set-Location -LiteralPath $root
    Start-Sleep -Seconds 15
    ./tools/watch-recording.ps1 -Serial $device
}
try {
    ./tools/endurance.ps1 -Serial $Serial -Seconds 7200
    if((adb shell sha256sum $path).Split(' ')[0] -ne $hash){throw 'APK changed during test'}
    python tools/recording_evidence.py --version $version --page-bytes $pages --serial $Serial --apk-sha256 $hash
    if($LASTEXITCODE){throw 'Review the two-hour recording evidence'}
    Copy-Item ".work/endurance-$Serial.log" deliverables/android/endurance-2h.log
    Copy-Item verification/recording-2h.json deliverables/recording-2h.json
} finally {
    Stop-Job $watch
    Receive-Job $watch
    Remove-Job $watch
}
