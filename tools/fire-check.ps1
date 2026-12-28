# Run only with permission to install and remove these two temporary packages.
param([Parameter(Mandatory)][string]$Serial,[Parameter(Mandatory)][string]$Apk,
      [Parameter(Mandatory)][ValidateSet('before','after')][string]$Tag)
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.product.manufacturer).Trim() -ne 'Amazon'){throw 'Expected Amazon hardware'}
if(!(adb shell dumpsys power | Select-String 'mWakefulness=Awake')){throw 'Tablet asleep'}
if(adb shell pm list packages com.presentavio | Select-String '^package:com\.presentavio\.'){throw 'Existing installation. Leave it untouched.'}
$pkg='com.presentavio.studio'
$test='com.presentavio.releasetest'
$log=".work/fire-$Tag.log"
$installed=@()
try {
    foreach($item in @(@($pkg,$Apk),@($test,'.work/release-smoke/test-signed.apk'))){
        $out=adb install --no-incremental $item[1]
        if($LASTEXITCODE -or !($out -match 'Success')){throw "Install failed: $out"}
        $installed+=$item[0]
    }
    $version=adb shell dumpsys package $pkg | Select-String 'versionName=' | Select-Object -First 1
    $version.Line.Trim()|Set-Content $log
    adb shell getprop ro.product.model >> $log
    adb shell getprop ro.build.version.sdk >> $log
    foreach($i in 1..4){
        adb shell am start -S -W -n "$pkg/com.presentavio.MainActivity" >> $log
        Start-Sleep -Seconds 4
    }
    adb shell am instrument -w -e reader yes "$test/.ReleaseSmoke" >> $log
    if(!(Select-String 'amazonApi=PASS' $log) -or !(Select-String 'reader=PASS' $log) -or !(Select-String 'speech=PASS' $log)){throw "Review $log"}
} finally {
    foreach($name in $test,$pkg){
        if($installed -contains $name){adb uninstall $name}
    }
    if(adb shell pm list packages com.presentavio | Select-String '^package:com\.presentavio\.'){throw 'Review temporary package cleanup'}
    'Cleanup verified'
}
