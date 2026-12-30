from pathlib import Path
from PIL import Image
import csv,json,hashlib
root=Path('deliverables/store-assets')
assets=Path('app/src/main/assets')
tags=(assets/'locales.txt').read_text().split()
caption_keys=('Speech studio','Start rehearsal','Words per minute','Job interview',
              'Teleprompter','Audience questions','Speaking progress','Voice commands')
rows=list(csv.DictReader((root/'screenshots.csv').open(encoding='utf-8-sig')))
assert len(rows)==152 and {r['locale'] for r in rows}==set(tags)
assert len(set(r['master'] for r in rows))==152
for tag in tags:
 details=json.loads((root/'metadata'/(tag+'.json')).read_text(encoding='utf8'))
 assert details['locale']==tag and len(details['screens'])==8
 assert all(s['headline'].strip() for s in details['screens'])
 catalog=assets/(tag+'.json')
 if not catalog.exists():
  catalog=assets/(tag.split('-')[0]+'.json')
 labels=json.loads(catalog.read_text(encoding='utf8'))
 for key,screen in zip(caption_keys,details['screens'],strict=True):
  if screen['caption']!=labels[key]:
   raise ValueError(f'{tag}: screenshot caption differs from {key}')
for r in rows:
 assert r['version']=='1.2.6' and r['master'].startswith('masters/'+r['locale']+'/')
 for key,size in [('capture',(1280,800)),('master',(1920,1200))]:
  p=root/r[key]
  with Image.open(p) as im:
   assert im.size==size,p
   im.verify()
  r[key+'Sha256']=hashlib.sha256(p.read_bytes()).hexdigest()
with (root/'verified.csv').open('w',newline='',encoding='utf8') as f:
 writer=csv.DictWriter(f,fieldnames=list(rows[0]))
 writer.writeheader()
 writer.writerows(rows)
print('Verified 19 metadata files, 152 raw screenshots, 152 compositions and version labels.')

