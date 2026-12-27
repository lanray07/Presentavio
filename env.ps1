$env:ANDROID_AVD_HOME="$pwd\.work\avd"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:TEMP=$env:TMP="$pwd\.work\temp"
New-Item -ItemType Directory -Force -Path $env:TEMP,'deliverables/android' | Out-Null
$env:PATH="$env:ANDROID_HOME\platform-tools;$env:PATH"
$gradle=(Get-ChildItem "$HOME\.gradle\wrapper\dists\gradle-8.13-bin\*\*\bin\gradle.bat").FullName
