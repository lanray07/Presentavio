param([string]$Serial='emulator-5590',[string]$Tag='primary',[int]$Count=6)
$ErrorActionPreference='Stop'
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1' -or $Tag -notmatch '^[a-z0-9-]+$'){throw 'Use a dedicated emulator and a short label'}
$pkg='com.presentavio.studio'
$version=(adb shell dumpsys package $pkg | Select-String 'versionName=' | Select-Object -First 1).Line.Trim().Split('=')[1]
$pages=[int](adb shell getconf PAGE_SIZE)
$rows=foreach($i in 1..$Count){
 $start=adb shell am start -S -W -n "$pkg/com.presentavio.MainActivity"
 if(!($start -match 'LaunchState: COLD') -or !($start -match 'Status: ok')){throw "Not a cold launch: $start"}
 $ms=[int](($start -match '^TotalTime:')[0].Split(':')[1])
 Start-Sleep -Seconds 5
 $stats=adb shell dumpsys gfxinfo $pkg framestats
 $data=@($stats|Where-Object {$_ -match '^(Flags,|[01],)'}|ConvertFrom-Csv|Where-Object {$_.FrameCompleted -match '^\d+$' -and [long]$_.FrameCompleted -gt 0 -and [long]$_.FrameCompleted -lt [long]::MaxValue})
 if(!$data.Count){throw "No frame data"}
 $frames=[int](($stats -match '^Total frames rendered:')[0].Split(':')[1])
 $jank=[int]([regex]::Match(($stats -match '^Janky frames:')[0],'\d+').Value)
 $draw=[math]::Round(([long]$data[-1].FrameCompleted-[long]$data[0].FrameCompleted)/1e6)
 [pscustomobject]@{version=$version;pageBytes=$pages;run=$i;launchMs=$ms;lastFrameAfterFirstMs=$draw;frames=$frames;janky=$jank}
}
$rows|Export-Csv ".work/startup-$Tag.csv" -Encoding utf8
if($Tag -eq 'updated'){
 adb logcat -d -s ActivityTaskManager:I | Select-String 'Fully drawn com.presentavio.studio' |
    Select-Object -Last 6 | ForEach-Object { $_.Line } | Set-Content .work/startup-drawn-updated.log
}
$rows|Format-Table
