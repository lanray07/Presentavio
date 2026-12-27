param([string]$Serial='emulator-5590')
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
adb shell am instrument -w -e capture yes -e class 'com.presentavio.StudioTest#captures' com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> deliverables/android/captures.log
if(!(Select-String -SimpleMatch 'OK (1 test)' deliverables/android/captures.log)){throw 'Capture failed'}
adb exec-out run-as com.presentavio.studio tar -cf - -C files screens > .work/shots.tar
tar -xf .work/shots.tar -C .work
if($LASTEXITCODE){throw 'Capture extraction failed'}
New-Item -Type Directory -Force deliverables/store-assets/raw | Out-Null
Copy-Item .work/screens/* deliverables/store-assets/raw -Recurse -Force
./tools/screens.ps1
