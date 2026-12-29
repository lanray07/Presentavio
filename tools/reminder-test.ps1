param([Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference = 'Stop'
if ((adb -s $Serial shell getprop ro.boot.qemu) -ne '1') { throw 'Dedicated emulator required' }
$package = 'com.presentavio.studio'
$permission = 'android.permission.POST_NOTIFICATIONS'
$grant = $false
if ([int](adb -s $Serial shell getprop ro.build.version.sdk) -ge 33) {
    $state = adb -s $Serial shell dumpsys package $package |
        Select-String 'android\.permission\.POST_NOTIFICATIONS: granted=(true|false)'
    if (@($state).Count -ne 1) { throw 'Cannot determine existing notification permission' }
    $grant = $state.Line.Contains('granted=false')
}
try {
    if ($grant) {
        adb -s $Serial shell pm grant $package $permission
        if ($LASTEXITCODE) { throw 'Notification grant failed' }
    }
    $result = adb -s $Serial shell am instrument -w -e class com.presentavio.ReminderDeviceTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner
    $result
    if ($LASTEXITCODE -or !($result -match 'OK \(1 test\)')) { throw 'Reminder test failed' }
} finally {
    if ($grant) {
        adb -s $Serial shell pm revoke $package $permission
        if ($LASTEXITCODE) { throw 'Notification permission cleanup failed' }
    }
}
