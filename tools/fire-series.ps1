# Explicitly authorized temporary installs only. No microphone or store interaction.
param([Parameter(Mandatory)][string]$Serial,
      [string]$Previous='.work/old19.apk',[string]$Current='.work/new19.apk',
      [switch]$Sustained)
$ErrorActionPreference='Stop'
$prefix=if($Sustained){'sustained19'}else{'fire19'}
$source=if($Sustained){'sustained'}else{'fire'}
foreach($round in 'A','B','C','D'){
    # Allow the package manager to reclaim storage before another install.
    if ($round -ne 'A') { Start-Sleep -Seconds 65 }
    $before=$round -in 'A','D'
    $tag=if($before){'before'}else{'after'}
    $apk=if($before){$Previous}else{$Current}
    $log=".work/$prefix-$round"
    ./tools/fire-check.ps1 -Serial $Serial -Apk $apk -Tag $tag -Sustained:$Sustained *> "$log-run.log"
    Copy-Item ".work/$source-$tag.log" "$log.log"
    Get-Content "$log.log" | Select-String 'window\d+='
}
if($Sustained){
    python tools/frame_results.py --sustained
    if($LASTEXITCODE){throw 'Invalid sustained measurement'}
}
