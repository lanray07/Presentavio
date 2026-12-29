# Run from the repository root on the publisher's Windows profile.
param(
    [Parameter(Mandatory)][string]$UnsignedApk,
    [Parameter(Mandatory)][string]$ExpectedSHA256,
    [Parameter(Mandatory)][string]$OutputApk
)
$ErrorActionPreference='Stop'
$primary="$HOME/.android/signing/Presentavio"
$publisher='FC482A71EAD643721C9029BE0C08A4C8AE9092E70C175CBB8B12C6D70C51D30A'
if((Get-FileHash -LiteralPath "$primary/publisher.der").Hash -ne $publisher){throw 'Unexpected publisher'}
if((Get-FileHash -LiteralPath $UnsignedApk).Hash -ne $ExpectedSHA256){throw 'Unexpected input APK'}
if(Test-Path -LiteralPath $OutputApk){throw 'Output already exists'}
if(Test-Path Env:PV_SIGN_PASS){throw 'PV_SIGN_PASS already in use'}
python tools/check_apk.py --require-key $UnsignedApk
if($LASTEXITCODE){throw 'Invalid release input'}
try {
    $secret=Get-Content -LiteralPath "$primary/password.dpapi" | ConvertTo-SecureString
    $env:PV_SIGN_PASS=[System.Net.NetworkCredential]::new('',$secret).Password
    & "$env:ANDROID_HOME/build-tools/36.0.0/apksigner.bat" sign --ks "$primary/presentavio.p12" --ks-type PKCS12 --ks-key-alias presentavio --ks-pass env:PV_SIGN_PASS --key-pass env:PV_SIGN_PASS --v4-signing-enabled false --out $OutputApk $UnsignedApk
    if($LASTEXITCODE){throw 'Signing failed'}
}finally{
    Remove-Item Env:PV_SIGN_PASS -ErrorAction SilentlyContinue
    if($secret){$secret.Dispose()}
}
& "$PSScriptRoot/release-check.ps1" -Apk $OutputApk -CertificateSHA256 $publisher -UnsignedInput $UnsignedApk
