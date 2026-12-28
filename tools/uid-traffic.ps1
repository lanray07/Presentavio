# Read only the test app's cumulative socket byte counts, never packet contents.
param([string]$Serial='emulator-5590')
. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Dedicated emulator required'}
$package=adb shell pm list packages -U com.presentavio.studio | Where-Object {$_ -match '^package:com\.presentavio\.studio uid:\d+$'}
if(!$package){throw 'Missing test app'}
$uid=($package -split ':')[-1]
$stats=adb shell dumpsys netstats detail
$header=[array]::IndexOf($stats.Trim(),'uid rxBytes rxPackets txBytes txPackets')
if($header -lt 1 -or $stats[$header-1].Trim() -ne 'mAppUidStatsMap:'){throw 'No per-UID counters'}
$found=$false
for($i=$header+1;$i -lt $stats.Count;$i++){
    if($stats[$i] -notmatch '^\s*(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s*$'){break}
    $found=$true
    if($Matches[1] -eq $uid){return [pscustomobject]@{rxBytes=[long]$Matches[2];txBytes=[long]$Matches[4]}}
}
if(!$found){throw 'Empty counters'}
[pscustomobject]@{rxBytes=0;txBytes=0}
