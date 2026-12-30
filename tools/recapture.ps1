param([string]$Serial='emulator-5590')
# Only rerun failed frames from the dedicated emulator that produced the original batch.
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Requires dedicated emulator'}
$redo=([string](Get-Content -Raw .work/redo.txt)).Trim()
if(!$redo){return}
if($redo -notmatch '^[a-zA-Z0-9_,-]+$'){throw 'Invalid frame list'}
if(adb shell dumpsys window | Select-String 'mCurrentFocus=.*Application Not Responding'){throw 'Dismiss external windows before recapture'}
adb shell am instrument -w -e capture yes -e windowOnly yes -e redo $redo -e class 'com.presentavio.StudioTest#captures' com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> deliverables/android/recapture.log
if(!(Select-String -SimpleMatch 'OK (1 test)' deliverables/android/recapture.log)){throw 'Recapture failed'}
foreach($frame in $redo.Split(',')){
 if($frame -notmatch '^([a-zA-Z0-9-]+)_([1-8])$'){throw 'Invalid locale or index'}
 $relative="$($Matches[1])/0$($Matches[2]).png"
 New-Item -ItemType Directory -Force ".work/screens/$($Matches[1])" | Out-Null
 adb exec-out run-as com.presentavio.studio cat "files/screens/$relative" > ".work/screens/$relative"
 if($LASTEXITCODE){throw 'Missing screenshot'}
 Copy-Item ".work/screens/$relative" "deliverables/store-assets/raw/$relative" -Force
}
python tools/check_shots.py
if($LASTEXITCODE -or (Get-Item .work/redo.txt).Length){throw 'Review remaining frames before composition'}

