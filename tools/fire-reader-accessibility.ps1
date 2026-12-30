# Run on an authorized Fire tablet with neither package installed.
# No microphone grants, device setting changes or store actions.
param([Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference = 'Stop'
. ./env.ps1
$env:ANDROID_SERIAL = $Serial
if ((adb shell getprop ro.product.manufacturer) -ne 'Amazon') { throw 'Amazon hardware required' }
if (!(adb shell dumpsys power | Select-String 'mWakefulness=Awake')) { throw 'Tablet asleep' }
$packages = adb shell pm list packages com.presentavio
if ($LASTEXITCODE -or $packages) { throw 'Cannot verify clean device. Existing apps left untouched.' }

$suite = 'com.presentavio.LayoutDeviceTest'
$cases = @(
    'phaseRemainsAccessibleWithoutResizingScript'
    'accessibleReaderControlsFollowLanguageAndTimer'
    'clockSemanticsTrackPlaybackAndLocale'
    'mirroredTextPixels'
    'arabicLayout'
)
$tests = ($cases | ForEach-Object { "$suite#$_" }) -join ','
$installed = @()
try {
    foreach ($item in @(
        @('com.presentavio.studio', 'app/build/outputs/apk/debug/app-debug.apk'),
        @('com.presentavio.studio.test', 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
    )) {
        $output = adb install --no-incremental $item[1]
        if ($LASTEXITCODE -or !($output -match 'Success')) { throw "Install failed: $output" }
        $installed += $item[0]
    }
    $runner = 'com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner'
    $result = adb shell am instrument -w -e class $tests $runner
    $result
    if ($LASTEXITCODE -or !($result -contains "OK ($($cases.Count) tests)")) {
        throw 'Reader accessibility checks failed'
    }
} finally {
    [array]::Reverse($installed)
    foreach ($package in $installed) { adb uninstall $package }
    $remaining = adb shell pm list packages com.presentavio
    if ($LASTEXITCODE -or $remaining) { throw 'Check temporary package cleanup' }
    'Cleanup verified'
}
