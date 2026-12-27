param([string]$Serial='emulator-5590')
. ./env.ps1
$ErrorActionPreference="Stop"
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Requires a disposable emulator'}
$runner='com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner'
foreach($code in 'es','fr','de','it','pl','nl','hi','ja'){
 $file=".work/asr/$code.zip"
 if(!(Test-Path $file)){throw "Missing $file. Run python tools/speech_catalog.py first."}
 adb push $file /data/local/tmp/pv-model.zip
 if($LASTEXITCODE){throw "Failed to copy $code"}
 adb shell "cat /data/local/tmp/pv-model.zip | run-as com.presentavio.studio sh -c 'cat > cache/qa-pack.zip'"
 if($LASTEXITCODE){throw "Failed to stage $code"}
 adb shell am instrument -w -e pack $code -e class com.presentavio.PackTest $runner *> ".work/pack-$code.log"
 Get-Content ".work/pack-$code.log" -First 8
 $proof=adb logcat -d -s PresentavioASR:I | Select-String "Opened and decoded silence with vosk-model-small-$code-" | Select-Object -Last 1
 if(!$proof){throw "Missing native decoder evidence for $code"}
 if($code -eq "es"){$proof.Line | Set-Content .work/pack-loads.log}else{$proof.Line | Add-Content .work/pack-loads.log}
}
adb shell rm -f /data/local/tmp/pv-model.zip
foreach($code in 'es','fr','de','it','pl','nl','hi','ja'){
 if(!(Select-String -SimpleMatch 'OK (1 test)' ".work/pack-$code.log")){throw "See .work/pack-$code.log"}
}
