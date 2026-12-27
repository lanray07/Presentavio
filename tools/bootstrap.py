"""Download pinned release inputs. No user recordings or credentials are used."""
from pathlib import Path
import hashlib,urllib.request
root=Path(__file__).resolve().parents[1]
sources=[
('app/libs/commons-lang3.jar','https://repo.maven.apache.org/maven2/org/apache/commons/commons-lang3/3.18.0/commons-lang3-3.18.0.jar','4eeeae8d20c078abb64b015ec158add383ac581571cddc45c68f0c9ae0230720'),
('app/speech/en.zip','https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip','30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498'),
('app/libs/vosk.aar','https://repo.maven.apache.org/maven2/com/alphacephei/vosk-android/0.3.75/vosk-android-0.3.75.aar','ab2f8b91ac8051561aa325546b35fed9a68b36b8121bac5c6fb927525c4adfad'),
('app/libs/jna.aar','https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.18.1/jna-5.18.1.aar','7f053e3ec99e14dd71259c82c1c8a02738d64a13c31226b2acc170f3060951e0')]
for name,url,pin in sources:
 p=root/name
 p.parent.mkdir(parents=True,exist_ok=True)
 if not p.exists():
  part=p.with_suffix('.part')
  urllib.request.urlretrieve(url,part)
  if hashlib.sha256(part.read_bytes()).hexdigest()!=pin:raise ValueError('Rejected '+name)
  part.replace(p)
 if hashlib.sha256(p.read_bytes()).hexdigest()!=pin:raise ValueError('Invalid '+name)
 print('verified',name)
