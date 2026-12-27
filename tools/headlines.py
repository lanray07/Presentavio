from pathlib import Path
import json
heads={l:vals for l,*vals in (line.split('|') for line in Path('tools/headlines.txt').read_text(encoding='utf8').splitlines())}
for p in Path('deliverables/store-assets/metadata').glob('*.json'):
 d=json.loads(p.read_text(encoding='utf8'))
 for s,t in zip(d['screens'],heads[p.stem.split('-')[0]],strict=True):
  s['headline']=t.replace('Practise','Practice') if p.stem=='en-US' else t
 if p.stem=='fr-CA':d['screens'][3]['headline']='Préparez vos réponses en entrevue'
 if p.stem=='pt-BR':d['screens'][0]['headline']='Prepare sua apresentação'
 p.write_text(json.dumps(d,ensure_ascii=False,indent=2),encoding='utf8')
