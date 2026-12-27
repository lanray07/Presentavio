from pathlib import Path
import zipfile,csv,hashlib,json
r=Path("deliverables")
with (r/'android/artifacts.txt').open('w',encoding='utf8') as report:
 for apk in sorted((r/'android').glob('*.apk')):
  with zipfile.ZipFile(apk) as z:
   assert z.testzip()==None
   for file in Path('app/src/main/assets').glob('*'):
    assert file.read_bytes()==z.read('assets/'+file.name),file
   assert z.read('assets/en.zip')==Path('app/speech/en.zip').read_bytes()
   for arch in (('armeabi-v7a','x86') if 'legacy32' in apk.name else ('arm64-v8a','x86_64')):
    for lib in ('vosk','jnidispatch'):
     assert z.getinfo(f'lib/{arch}/lib{lib}.so').file_size>0
   assert 'classes.dex' in z.namelist()
   assert 'assets/sample.wav' not in z.namelist()
   print(apk.name,apk.stat().st_size,hashlib.sha256(apk.read_bytes()).hexdigest(),'assets verified',file=report)
with (r/'DELIVERABLES_MANIFEST.csv').open('w',newline='',encoding='utf8') as f:
 w=csv.writer(f);w.writerow(['file','bytes','sha256'])
 for p in sorted(r.rglob('*')):
  if p.is_file() and p.name!='DELIVERABLES_MANIFEST.csv':w.writerow([p.relative_to(r).as_posix(),p.stat().st_size,hashlib.sha256(p.read_bytes()).hexdigest()])
