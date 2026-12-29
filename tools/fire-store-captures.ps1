# Run from PowerShell 7.4+ on an authorized, empty KFTRWI after endurance cleanup.
param([Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSVersion -lt [version]'7.4') { throw 'Binary redirection requires PowerShell 7.4+' }
. ./env.ps1
$env:ANDROID_SERIAL = $Serial
$package = 'com.presentavio.studio'
$test = "$package.test"
function Assert-EmptyFire {
    $packages = adb shell pm list packages com.presentavio
    if ($LASTEXITCODE -or ($packages | Select-String '^package:com\.presentavio\.')) {
        throw 'Check the device first. Existing installations must be left alone.'
    }
}
if ((adb shell getprop ro.product.model).Trim() -ne 'KFTRWI' -or
    (adb shell getprop ro.product.manufacturer).Trim() -ne 'Amazon' -or
    !(adb shell dumpsys power | Select-String 'mWakefulness=Awake')) { throw 'Expected awake KFTRWI' }
Assert-EmptyFire
$output = New-Item -ItemType Directory -Path ".work/fire-store-$(Get-Date -Format yyyyMMdd-HHmmss)"
$apk = 'app/build/outputs/apk/debug/app-debug.apk'
$expected = (Get-FileHash $apk).Hash
$installed = @()
try {
    foreach ($item in @(@($package,$apk),@($test,'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'))) {
        $result = adb install --no-incremental $item[1]
        if ($LASTEXITCODE -or !($result -match 'Success')) { throw "Install failed $result" }
        $installed += $item[0]
    }
    $path = (adb shell pm path $package | Select-Object -First 1) -replace '^package:',''
    if ((adb shell sha256sum $path).Split(' ')[0] -ne $expected) { throw 'Installed APK differs' }
    $expected | Set-Content "$output/apk-sha256.txt"
    # The app-window path uses synthetic fixtures and needs no microphone permission.
    adb shell am instrument -w -e capture yes -e windowOnly yes -e class 'com.presentavio.StudioTest#captures' "$test/androidx.test.runner.AndroidJUnitRunner" *> "$output/run.log"
    if ($LASTEXITCODE -or !(Select-String 'OK \(1 test\)' "$output/run.log")) { throw "Check $output/run.log" }
    adb exec-out run-as $package tar -cf - -C files screens > "$output/screens.tar"
    if ($LASTEXITCODE) { throw 'Unable to copy the screenshot folder' }
    tar -xf "$output/screens.tar" -C $output
    if ($LASTEXITCODE) { throw 'Unable to extract screenshots' }
    foreach ($tag in ((Get-Content app/src/main/assets/locales.txt -Raw).Trim() -split '\s+')) {
        foreach ($i in 1..8) {
            if (!(Test-Path "$output/screens/$tag/0$i.png")) { throw "Missing $tag image $i" }
        }
    }
    Write-Output "Captured app windows in $output/screens"
} finally {
    foreach ($name in $test,$package) {
        if ($installed -contains $name) { adb uninstall $name }
    }
    Assert-EmptyFire
    Write-Output 'Cleanup verified'
}
