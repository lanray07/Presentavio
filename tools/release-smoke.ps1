param([string]$Serial='emulator-5592',[int]$PageBytes=16384,[switch]$BuildOnly)
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
$bin="$env:ANDROID_HOME/build-tools/36.0.0"
$jar="$env:ANDROID_HOME/platforms/android-36/android.jar"
$dir='.work/release-smoke'
New-Item -ItemType Directory -Force $dir|Out-Null
javac --release 11 -cp $jar -d $dir tools/release-smoke/ReleaseSmoke.java tools/release-smoke/UpgradeSmoke.java
if($LASTEXITCODE){throw 'Compile failed'}
& "$bin/d8.bat" --min-api 26 --lib $jar --output $dir "$dir/com/presentavio/releasetest/ReleaseSmoke.class" "$dir/com/presentavio/releasetest/UpgradeSmoke.class"
if($LASTEXITCODE){throw 'DEX failed'}
& "$bin/aapt2.exe" link -I $jar --manifest tools/release-smoke/AndroidManifest.xml -A app/src/androidTest/assets -o "$dir/test.apk"
if($LASTEXITCODE){throw 'Link failed'}
jar uf "$dir/test.apk" -C $dir classes.dex
if($LASTEXITCODE){throw 'Test archive failed'}
& "$bin/apksigner.bat" sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "$dir/test-signed.apk" "$dir/test.apk"
if($LASTEXITCODE){throw 'Test certificate failed'}
if($BuildOnly){return}
if((adb shell getprop ro.boot.qemu).Trim() -ne '1' -or [int](adb shell getconf PAGE_SIZE) -ne $PageBytes){throw 'Unexpected test device'}
if(adb shell run-as com.presentavio.studio ls files|Select-String '\.pending$'){throw 'Recording pending'}
try {
 foreach($apk in '.work/new19.apk',"$dir/test-signed.apk"){
    adb install --no-incremental -r $apk
    if($LASTEXITCODE){throw "Test install failed: $apk"}
 }
 $log="deliverables/android/release-smoke-$PageBytes.log"
 adb shell am instrument -w com.presentavio.releasetest/.ReleaseSmoke *> $log
 Get-Content $log -First 7
 if(!(Select-String 'amazonApi=PASS' $log) -or !(Select-String "pageBytes=$PageBytes" $log) -or !(Select-String 'speech=PASS' $log)){throw "Check $log"}
} finally {
 adb uninstall com.presentavio.releasetest
 adb install --no-incremental -r app/build/outputs/apk/debug/app-debug.apk
 if($LASTEXITCODE){throw 'Restore debug app'}
}
