$ErrorActionPreference="Stop"
$dir=New-Item -ItemType Directory -Force app/src/androidTest/assets
$v=New-Object -ComObject SAPI.SpVoice
$f=New-Object -ComObject SAPI.SpFileStream
$f.Format.Type=18
$f.Open("$($dir.FullName)\sample.wav",3,$false)
try {
 $v.AudioOutputStream=$f
 $v.Rate=-1
 $v.Speak("Today I want to tell you about our community garden. We started with one empty plot. Um, we asked our neighbours to join us. Now we share seeds, stories and a place to meet.")
} finally { $f.Close() }
@"
import wave
p='app/src/androidTest/assets/sample.wav'
with wave.open(p) as f:
 assert (f.getnchannels(),f.getsampwidth(),f.getframerate())==(1,2,16000)
 data=f.readframes(f.getnframes())
with wave.open(p,'wb') as f:
 f.setparams((1,2,16000,0,'NONE',''))
 f.writeframes(data)
"@ | python -
if($LASTEXITCODE){throw 'Fixture must be 16 kHz mono PCM16'}
