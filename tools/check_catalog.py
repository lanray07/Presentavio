from pathlib import Path
import json
base=Path('app/src/main/assets')
def read(p):return json.loads(p.read_text(encoding='utf8'))
ref=read(base/'en.json')
locales=(base/'locales.txt').read_text().split()
assert len(set(locales))==19
for tag in locales:
 lang=tag.split('-')[0]
 data=read(base/(lang+'.json'))
 if (base/(tag+'.json')).exists():data.update(read(base/(tag+'.json')))
 missing=[k for k in ref if not data.get(k,'').strip()]
 if missing:raise ValueError((tag,missing[:5]))
print(len(locales),'locales with',len(ref),'non-empty entries including regional fallback')
