. ./env.ps1
$ErrorActionPreference='Stop'
./tools/package.ps1
$root='deliverables/android'
$tools=Join-Path $env:ANDROID_HOME 'build-tools/36.0.0'
foreach($item in 'release-unsigned','debug','legacy32-unsigned'){
    $apk="$root/Presentavio-$item.apk"
    $page=16
    $options=@()
    if($item -like 'legacy32*'){
        $page=4
        $options=@('--legacy32')
        & "$tools/aapt.exe" dump badging $apk > "$root/legacy-manifest.log"
        if($LASTEXITCODE -or !(Select-String -SimpleMatch "versionCode='12' versionName='1.2.5-legacy32'" "$root/legacy-manifest.log")){throw 'Legacy version mismatch'}
    }
    $log=if($item -eq 'release-unsigned'){"$root/native-check.txt"}else{"$root/native-$item.txt"}
    python tools/native_check.py @options $apk > $log
    if($LASTEXITCODE){throw "Native ELF check failed for $item"}
    & "$tools/zipalign.exe" -c -P $page 4 $apk
    "zipalign exit $LASTEXITCODE" >> $log
    if($LASTEXITCODE){throw "ZIP alignment failed for $item"}
}
python tools/check_distribution.py
if($LASTEXITCODE){throw 'Inspect draft listings and package'}
