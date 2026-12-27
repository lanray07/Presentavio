python tools/check_shots.py
if($LASTEXITCODE){throw 'Frame check failed'}
if((Get-Item .work/redo.txt).Length){./tools/recapture.ps1 -Serial $env:ANDROID_SERIAL}
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
$root=Join-Path $pwd 'deliverables/store-assets'
$navy=[Drawing.ColorTranslator]::FromHtml('#152C3E')
$gold=[Drawing.SolidBrush]::new([Drawing.ColorTranslator]::FromHtml('#FFCB82'))
$mint=[Drawing.SolidBrush]::new([Drawing.ColorTranslator]::FromHtml('#A7E3CF'))
$manifest=foreach($locale in Get-ChildItem "$root/raw" -Directory){
 $tag=$locale.Name
 $info=Get-Content "$root/metadata/$tag.json" -Raw -Encoding utf8 | ConvertFrom-Json
 $dest=New-Item -ItemType Directory -Force "$root/masters/$tag"
 $font=if($tag -eq 'hi-IN'){'Nirmala UI'}elseif($tag -eq 'ja-JP'){'Yu Gothic'}else{'Segoe UI'}
 $layout=[Drawing.StringFormat]::new()
 $layout.Alignment='Center'
 $layout.LineAlignment='Center'
 if($tag -eq 'ar'){$layout.FormatFlags=[Drawing.StringFormatFlags]::DirectionRightToLeft}
 foreach($file in Get-ChildItem $locale.FullName -Filter '*.png'){
 $index=[int]$file.BaseName-1
 $copy=$info.screens[$index]
 $target=Join-Path $dest.FullName $file.Name
 $inputs=@($file.LastWriteTime,(Get-Item "$root/metadata/$tag.json").LastWriteTime,(Get-Item $PSCommandPath).LastWriteTime)
 if(!(Test-Path $target) -or (Get-Item $target).LastWriteTime -le ($inputs|Sort-Object -Descending|Select-Object -First 1)){
 $screen=[Drawing.Image]::FromFile($file.FullName)
 if($screen.Width -ne 1280 -or $screen.Height -ne 800){throw $file.Name}
 $out=[Drawing.Bitmap]::new(1920,1200)
 $g=[Drawing.Graphics]::FromImage($out)
 $g.Clear($navy);$g.TextRenderingHint='AntiAliasGridFit'
 $g.InterpolationMode='HighQualityBicubic'
 $g.DrawImage($screen,160,172,1600,1000)
 $bar=[Drawing.Font]::new('Segoe UI',20,[Drawing.FontStyle]::Bold)
 $g.DrawString('Presentavio    /    0'+($index+1),$bar,$gold,([Drawing.RectangleF]::new(40,10,1840,36)),$layout)
 $bar.Dispose()
 foreach($part in @(@($copy.headline,39,46,72),@($copy.caption,21,118,40))){
 $sz=$part[1]
 do{
 $f=[Drawing.Font]::new($font,$sz,[Drawing.FontStyle]::Bold)
 if($g.MeasureString($part[0],$f).Width -lt 1800){break}
 $f.Dispose();$sz-=2
 }while($sz -gt 8)
 $brush=if($part[2] -eq 46){[Drawing.Brushes]::White}else{$mint}
 $g.DrawString($part[0],$f,$brush,([Drawing.RectangleF]::new(30,$part[2],1860,$part[3])),$layout)
 $f.Dispose()
 }
 $out.Save((Join-Path $dest.FullName $file.Name),[Drawing.Imaging.ImageFormat]::Png)
 $screen.Dispose();$g.Dispose();$out.Dispose()
 }
 [pscustomobject]@{locale=$tag;version='1.2.3';device='Android 36 x86_64 AVD';capture="raw/$tag/$($file.Name)";pixels='1280x800';master="masters/$tag/$($file.Name)";masterPixels='1920x1200';review='NOT TESTED'}
 }
 $layout.Dispose()
}
$manifest | Export-Csv "$root/screenshots.csv" -NoTypeInformation -Encoding utf8
