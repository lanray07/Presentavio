param([string]$Serial='emulator-5590')
$ErrorActionPreference='Stop'
if ($PSVersionTable.PSVersion -lt [version]'7.4') { throw 'Binary redirection requires PowerShell 7.4+' }
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Requires dedicated emulator'}
adb shell am instrument -w -e capture yes -e windowOnly yes -e class 'com.presentavio.StudioTest#captures' com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> deliverables/android/captures.log
if(!(Select-String -SimpleMatch 'OK (1 test)' deliverables/android/captures.log)){throw 'Capture failed'}
adb exec-out run-as com.presentavio.studio tar -cf - -C files screens > .work/shots.tar
if($LASTEXITCODE){throw 'Screenshot transfer failed'}
$stage=New-Item -ItemType Directory -Path ".work/capture-$([guid]::NewGuid())"
tar -xf .work/shots.tar -C $stage.FullName
if($LASTEXITCODE){throw 'Capture extraction failed'}
foreach($tag in (Get-Content app/src/main/assets/locales.txt -Raw).Trim().Split(' ')){
 foreach($i in 1..8){
  if(!(Test-Path "$stage/screens/$tag/0$i.png")){throw "Missing screenshot $tag/$i"}
 }
}
New-Item -Type Directory -Force deliverables/store-assets/raw | Out-Null
Copy-Item "$stage/screens/*" deliverables/store-assets/raw -Recurse -Force
./tools/screens.ps1
