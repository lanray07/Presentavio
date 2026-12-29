# Inspect an already signed candidate without handling any private keys or publishing.
param([Parameter(Mandatory)][string]$Apk,[Parameter(Mandatory)][string]$CertificateSHA256,[string]$UnsignedInput)
$ErrorActionPreference='Stop'
$tools=Join-Path $env:ANDROID_HOME 'build-tools/36.0.0'
if ($CertificateSHA256 -notmatch '^[0-9a-fA-F]{64}$') {throw 'Expected 64 hex digits'}
$sign=& "$tools/apksigner.bat" verify --verbose --print-certs $Apk
if($LASTEXITCODE -or !($sign -match "certificate SHA-256 digest: $CertificateSHA256$") -or ($sign -match 'CN=Android Debug')) {throw 'Signature or publisher certificate check failed'}
& "$tools/zipalign.exe" -c -P 16 4 $Apk
if($LASTEXITCODE){throw 'ZIP alignment failed'}
python tools/native_check.py $Apk
if($LASTEXITCODE){throw 'Native alignment failed'}
$options = @()
if ($UnsignedInput) { $options = @('--unsigned-input', $UnsignedInput) }
python tools/check_apk.py --require-key $Apk @options
if($LASTEXITCODE){throw 'Release manifest or assets rejected'}
Get-FileHash $Apk -Algorithm SHA256
Write-Output 'Package checks passed. Device, store and editorial approval are separate.'
