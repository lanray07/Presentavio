"""Produce public QA evidence without machine paths, signing identities or speech content."""
from pathlib import Path
import hashlib,json,re,xml.etree.ElementTree as ET
root=Path('deliverables/android')
qa=Path('verification')
check=Path('.work')
def text(p):return p.read_text(encoding='utf-8-sig')
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def result(p,n):
 s=text(p)
 assert f'OK ({n} test'+('s' if n!=1 else '')+')' in s,p
 return float(re.search(r'Time: ([0-9.]+)',s)[1])
units={}
for p in Path('app/build/test-results/testDebugUnitTest').glob('TEST-*.xml'):
 suite=ET.parse(p).getroot()
 assert all(suite.attrib[f]=='0' for f in ('failures','errors','skipped'))
 units[suite.attrib['name']]=[t.attrib['name'] for t in suite.findall('testcase')]
assert sum(map(len,units.values()))==46
assert text(root/'airplane.log').strip()=='1'
assert 'BUILD SUCCESSFUL' in text(check/'final-build.log')
assert 'android.permission.INTERNET' not in text(root/'manifest.log')
assert 'Verifies' in text(root/'signature.log')
assert 'zipalign exit 0' in text(root/'native-check.txt')
apks={}
for p in sorted(root.glob('*.apk')):
 sha=digest(p)
 assert sha in text(root/'artifacts.txt')
 kind='debug' if 'debug' in p.name else 'release'
 build=Path('app/build/legacy32' if 'legacy32' in p.name else 'app/build')
 q=next((build/'outputs/apk'/kind).glob('*.apk'))
 assert sha==digest(q)
 apks[p.name]=dict(bytes=p.stat().st_size,sha256=sha)
packs=json.loads(text(Path('app/src/main/assets/speech-packs.json')))
imports={}
for code,pack in packs.items():
 if code=='en':continue
 assert 'Opened and decoded silence with '+pack['id'] in text(check/'pack-loads.log')
 imports[code]=result(check/f'pack-{code}.log',1)
def speech(p):
 lines=text(p).splitlines()
 metric=next(l for l in reversed(lines) if 'durationMs=' in l)
 follow=next(l for l in reversed(lines) if 'follow offsets=' in l)
 values={k:float(v) for k,v in re.findall(r'(\w+)=([0-9.]+)',metric)}
 values['scriptOffsets']=json.loads(re.search(r'offsets=(\[.*?\])',follow)[1])
 values['lastWord']=int(follow.split('cursor=')[-1])
 return values
data=dict(largeFontSeconds=result(root/'font-scale.log',2),version='1.2.1',artifacts=apks,unitTests=units,device='Android API 36 x86_64 tablet emulator, airplane mode, muted',instrumentationSeconds=result(root/'final-device.log',17),sample='One synthetic English SAPI prompt. No human speech benchmark.',coldInstallEarlierBuild=speech(check/'asr-first.log'),finalRun=speech(check/'asr-final.log'),optionalModelImportSeconds=imports,optionalTest='Invalid archive, pinned ZIP, native decoder with silence, removal. No language accuracy claim.')
(qa/'results.json').write_text(json.dumps(data,indent=2)+'\n',encoding='utf8')
print('Verified',len(apks),'APKs and',len(imports),'optional packs')

