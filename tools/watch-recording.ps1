param([string]$Serial='emulator-5590')
. ./env.ps1
$env:ANDROID_SERIAL=$Serial
if((adb shell getprop ro.boot.qemu).Trim() -ne '1'){throw 'Requires a dedicated test emulator'}
$pkg='com.presentavio.studio'
$trace='.work/recording7200.csv'
'elapsedSeconds,pcmFrames,fileBytes,processPssKB'|Set-Content $trace
$start=[DateTimeOffset]::Parse((Get-Content .work/start7200.txt))
for($i=0;$i -lt 158;$i++){
 if(Select-String 'OK \(|FAILURES|INSTRUMENTATION_FAILED|Process crashed' ".work/endurance-$Serial.log"){break}
 # A directory listing may catch the writer halfway through a block.
 # Re-read once. Keep the original if the second stat fails, and let
 # recording_evidence reject any unresolved partial frame.
 $length=$null
 for($attempt=0;$attempt -lt 2;$attempt++){
  $files=adb shell run-as $pkg ls -l files
  if(($files|Select-String '\.wav$'|Select-Object -First 1) -notmatch '\s+(\d+)\s+\d{4}-'){break}
  $length=[long]$Matches[1]
  if(($length-44)%640 -eq 0 -or $attempt -eq 1){break}
  Write-Warning "Partial WAV snapshot at $length bytes. Rechecking."
  Start-Sleep -Milliseconds 150
 }
 if($null -ne $length){
  $elapsed=[int]([datetimeoffset]::Now-$start).TotalSeconds
  $pss=0
  if(($i % 5) -eq 0 -and ((adb shell dumpsys meminfo $pkg|Select-String 'TOTAL PSS:') -match 'TOTAL PSS:\s+(\d+)')){$pss=$Matches[1]}
  "$elapsed,$([math]::Floor(($length-44)/640)),$length,$pss"|Add-Content $trace
 }
 Start-Sleep -Seconds 60
}
