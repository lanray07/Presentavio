"""Produce public QA evidence without machine paths, signing identities or speech content."""
from pathlib import Path
import hashlib,json,re,xml.etree.ElementTree as ET
from recording_evidence import verify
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
assert sum(map(len,units.values()))==50
assert text(root/'airplane.log').strip()=='1'
assert 'BUILD SUCCESSFUL' in text(root/'final-build.log')
assert 'android.permission.INTERNET' not in text(root/'manifest.log')
assert 'Verifies' in text(root/'signature.log')
for report, page in [('native-check.txt',16384), ('native-debug.txt',16384), ('native-legacy32-unsigned.txt',4096)]:
 content=text(root/report)
 assert 'zipalign exit 0' in content and 'FAIL' not in content
 assert content.count(f'PASS required={page}') == 8
 (qa/report).write_text(content,encoding='utf8')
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
data=dict(largeFontSeconds=result(root/'font-scale.log',2),version='1.2.6',artifacts=apks,unitTests=units,device='Android API 36 x86_64 tablet emulator, airplane mode, muted',instrumentationSeconds=result(root/'final-device.log',17),sample='One synthetic English SAPI prompt. No human speech benchmark.',finalRun=speech(check/'asr-final.log'),optionalModelImportSeconds=imports,optionalTest='Invalid archive, pinned ZIP, native decoder with silence, removal. No language accuracy claim.')
data['devicePageBytes']=int(text(root/'page-size.log').strip())
assert data['devicePageBytes'] == 16384
assert 'runtimePageBytes=16384' in text(check/'asr-final.log')
data['enduranceSeconds']=result(root/'endurance.log',1)
data['endurance']={k:int(x) for k,x in re.findall(r'(durationMs|wallMs|checkpoints|bytes)=(\d+)',text(root/'endurance.log'))}
assert data['endurance']['durationMs'] >= 120000
assert data['endurance']['checkpoints'] >= 7
assert data['endurance']['wallMs'] > 0
assert 'PASS frames=360000 bytes=230400044' in text(root/'writer-stress.log')
data['acceleratedWriter'] = dict(frames=360000, bytes=230400044, check='JDK 17 full PCM readback, debug app writer, synthetic sequence')
arm = root/'translated-arm.log'
data['arm64TranslationSmoke'] = ('PASS' if 'OK (1 test)' in text(arm) else 'FAIL') if arm.exists() else 'NOT TESTED'
if data['arm64TranslationSmoke']=='PASS':
 assert 'runtimePageBytes=16384' in text(root/'translated-asr.log')
 data['arm64TranslatedRun']=speech(root/'translated-asr.log')
assert data['endurance']['bytes'] == 44 + 32*data['endurance']['durationMs']
data['twoHourFixtureRecoveryMs']=int(re.findall(r'twoHourRecoveryMs=(\d+)',text(root/'recovery.log'))[-1])
data['nativeChecks']={'default':'16 KiB, arm64-v8a and x86_64','legacy32':'4 KiB only, armeabi-v7a and x86'}
assert len(apks)==3
data['reviewSafetySeconds']=result(root/'review-safety.log',2)
traffic=json.loads(text(root/'uid-traffic.json'))
assert traffic['before']==traffic['after']==dict(rxBytes=0,txBytes=0)
data['offlineSuiteUidBytes']=traffic
recording=json.loads(text(qa/'recording-2h.json'))
assert recording['version']==data['version']
assert recording['apkSha256']==apks['Presentavio-debug.apk']['sha256']
if recording['status']=='PASS':
 assert recording['durationMs']==7200000 and recording['frames']==360000
 verified=verify(text(root/'endurance-2h.log'),recording['samples'])
 assert all(recording[k]==v for k,v in verified.items())
else:
 assert recording['status']=='FAIL' and recording['attempts']
 for attempt in recording['attempts']:
  failure=json.loads(text(qa/attempt))
  assert failure['version']==data['version'] and failure['status']=='FAIL'
data['realtimeRecordingStatus']=recording['status']
data['realtimeRecording']='recording-2h.json'
(qa/'results.json').write_text(json.dumps(data,indent=2)+'\n',encoding='utf8')
print('Verified',len(apks),'APKs and',len(imports),'optional packs')
if recording['status']!='PASS':
 raise SystemExit('Two-hour recording gate failed. See verification/recording-2h.json')

