# Use a clean, disposable 16 KiB emulator with English UI and airplane mode enabled.
# No signing keys are needed beyond the Android debug key for the UI test driver.
param(
    [Parameter(Mandatory)][string]$Serial,
    [string]$Previous = 'Presentavio-1.2.6-17-production.apk',
    [string]$Current = 'Presentavio-1.2.6-18-production.apk'
)
$ErrorActionPreference = 'Stop'
. ./env.ps1
$env:ANDROID_SERIAL = $Serial
$app = 'com.presentavio.studio'
$driver = 'com.presentavio.releasetest'
if ((adb shell getprop ro.boot.qemu) -ne '1' -or (adb shell getconf PAGE_SIZE) -ne '16384' -or
    (adb shell settings get global airplane_mode_on) -ne '1') {
    throw 'A dedicated offline 16 KiB emulator is required'
}
$existing = adb shell pm list packages com.presentavio
if ($LASTEXITCODE -or $existing) { throw 'Existing packages must be left untouched' }

$hashes = @{
    seed = '0ff37c4e4d62a955de0115f33dc7f2369b1f591b089b254f881d26a4be011991'
    verify = '45eaf8e579bcbcc1f9681ebd7081fdc5af7c8a275b6fb21dd9498774a7fea5e5'
}
if ((Get-FileHash -LiteralPath $Previous).Hash -ne $hashes.seed -or
    (Get-FileHash -LiteralPath $Current).Hash -ne $hashes.verify) {
    throw 'Expected the reviewed publisher APKs for builds 17 and 18'
}
./tools/release-smoke.ps1 -BuildOnly
$installed = @()
try {
    adb install --no-incremental .work/release-smoke/test-signed.apk
    if ($LASTEXITCODE) { throw 'Cannot install the UI test driver' }
    $installed += $driver
    foreach ($stage in 'seed','verify') {
        if ($stage -eq 'seed') {
            adb install --no-incremental $Previous
            if ($LASTEXITCODE) { throw 'Cannot install build 17' }
            $installed += $app
        } else {
            adb shell am force-stop $app
            adb install --no-incremental -r $Current
            if ($LASTEXITCODE) { throw 'In-place upgrade failed' }
        }
        $path = (adb shell pm path $app | Select-Object -First 1) -replace '^package:', ''
        if (!$path -or (adb shell sha256sum $path).Split(' ')[0] -ne $hashes[$stage]) {
            throw 'Unexpected installed APK'
        }
        $before = ./tools/uid-traffic.ps1 -Serial $Serial
        adb shell am start -W -n "$app/com.presentavio.MainActivity"
        if ($LASTEXITCODE) { throw 'Launch failed' }
        $output = adb shell am instrument -w -e stage $stage "$driver/.UpgradeSmoke"
        $output
        if ($LASTEXITCODE -or !($output -contains "INSTRUMENTATION_RESULT: $stage=PASS") -or
            !($output -contains 'INSTRUMENTATION_CODE: -1')) { throw "Failed $stage" }
        $after = ./tools/uid-traffic.ps1 -Serial $Serial
        if ($before.rxBytes -ne $after.rxBytes -or $before.txBytes -ne $after.txBytes) {
            throw 'Unexpected network activity'
        }
        $details = adb shell dumpsys package $app
        foreach ($permission in 'RECORD_AUDIO','POST_NOTIFICATIONS') {
            if (!($details -match "android\.permission\.$permission\: granted=false")) {
                throw "Expected $permission to remain denied"
            }
        }
    }
} finally {
    foreach ($package in $installed) { adb uninstall $package }
    $remaining = adb shell pm list packages com.presentavio
    if ($LASTEXITCODE -or $remaining) { throw 'Check temporary package cleanup' }
    'Cleanup verified'
}
