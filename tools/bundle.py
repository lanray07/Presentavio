from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED,ZIP_STORED
import json,csv,subprocess,sys
from PIL import Image
subprocess.run([sys.executable,'tools/amazon_forms.py'],check=True)
r=Path('deliverables')
tags=Path('app/src/main/assets/locales.txt').read_text().split()
assert len(tags)==19
with (r/'store-assets/screenshots.csv').open(encoding='utf-8-sig') as f:assert len(list(csv.DictReader(f)))==152
for tag in tags:
 for kind,size in [('masters',(1920,1200)),('raw',(1280,800))]:
  for i in range(1,9):
   with Image.open(r/'store-assets'/kind/tag/f'0{i}.png') as im:
    assert im.size==size
    im.verify()
print('PASS 152 captures and 152 masters')
with ZipFile('Presentavio-source.zip','w',ZIP_DEFLATED) as z:
 for k in ['.env.example','.gitignore','README.md','verification','.gitattributes','settings.gradle.kts','gradle.properties','gradlew','gradlew.bat','env.ps1','app/build.gradle.kts','app/proguard-rules.pro','app/src','app/schemas','gradle/wrapper','tools','deliverables/examples','deliverables/brand-assets','deliverables/store-assets/metadata','deliverables/CONTENT_MANIFEST.csv','deliverables/MODEL_LICENSE_REGISTER.csv','deliverables/LANGUAGE_SUPPORT_MATRIX.csv','deliverables/DEVICE_SUPPORT.md','deliverables/AMAZON.md','deliverables/Amazon-submission.html','deliverables/Amazon-submission.csv','deliverables/PRIVACY.md','deliverables/ASSETS.md','deliverables/ANALYSIS.md','deliverables/RELEASE_READINESS.md','deliverables/AMAZON_TESTS.md','deliverables/amazon.sdktester.json','deliverables/ACCEPTANCE.md','deliverables/results.json','deliverables/startup.json','deliverables/frames-1.2.6.json','deliverables/startup-1.2.6.json','deliverables/fire-interruption-1.2.6.json','deliverables/fire-permission-1.2.6.json','deliverables/sustained-1.2.6.json','deliverables/recording-2h-1.2.5.json','deliverables/recording-2h-1.2.2.json','deliverables/recording-2h.json','deliverables/speech-packs.json']:
  p=Path(k)
  for f in ([p] if p.is_file() else sorted(p.rglob('*'))):
   if f.is_file() and f.suffix.lower() not in ('.pem','.wav','.jks','.p12','.keystore') and '__pycache__' not in str(f):z.write(f)
with ZipFile('Presentavio-deliverables.zip','w',ZIP_STORED) as z:
 for p in sorted(r.rglob('*')):
  if p.is_file():z.write(p)
for p in Path('.').glob('Presentavio-*.zip'):
 with ZipFile(p) as z:assert not z.testzip();print(p,len(z.namelist()),p.stat().st_size)
