"""Synchronize draft store metadata and coverage from production assets."""
from pathlib import Path
import json,csv
assets=Path('app/src/main/assets')
root=Path('deliverables')
def read(p):return json.loads(p.read_text(encoding='utf8'))
packs=read(assets/'speech-packs.json')
base=read(assets/'en.json')
with (root/'LANGUAGE_SUPPORT_MATRIX.csv').open('w',encoding='utf8',newline='') as f:
 w=csv.writer(f)
 w.writerow('locale keys nonempty identical_to_english human_review model delivery voice_commands speech_output segmentation filler_review listing_approval'.split())
 for tag in (assets/'locales.txt').read_text().split():
  lang=tag.split('-')[0]
  d=read(assets/(lang+'.json'))
  if (assets/(tag+'.json')).exists():d.update(read(assets/(tag+'.json')))
  w.writerow([tag,len(base),sum(bool(d[k].strip()) for k in base),sum(d[k]==v for k,v in base.items()),'NOT TESTED',packs.get(lang,{}).get('id','none'),'bundled' if lang=='en' else 'manual ZIP' if lang in packs else 'manual transcript','device dependent','device dependent','BreakIterator','NOT TESTED','BLOCKED'])
  p=root/'store-assets/metadata'/(tag+'.json')
  data=read(p)
  parts=data['longDescription'].split('\n\n')
  data['longDescription']='\n\n'.join(x for x in parts if x!=d['Automatic transcription is unavailable.'])
  p.write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf8')
p=root/'MODEL_LICENSE_REGISTER.csv'
rows=[r for r in csv.reader(p.read_text(encoding='utf8').splitlines()) if not r[0].lower().startswith(('vosk','jna'))]
for lang,entry in packs.items():
 model=entry['id']
 rows.append([model,'https://alphacephei.com/vosk/models/'+model+'.zip','offline speech','yes' if lang=='en' else 'optional ZIP',lang,'Apache-2.0 per catalog, publisher review pending','NOT TESTED'])
rows.extend([['Vosk Android 0.3.75','https://github.com/alphacep/vosk-api','decoder','yes','see catalog','Apache-2.0, native notices REVIEW','NOT TESTED'],['JNA 5.18.1','https://github.com/java-native-access/jna','native bridge','yes','see catalog','Apache-2.0 option, transitive review pending','NOT TESTED']])
with p.open('w',encoding='utf8',newline='') as f:csv.writer(f).writerows(rows)

