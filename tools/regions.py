from pathlib import Path
import json
root=Path('app/src/main/assets')
for tag in ('en-US','en-AU','es-419','fr-CA','pt-BR'):
 p=root/(tag+'.json')
 base=json.loads((root/(tag[:2]+'.json')).read_text(encoding='utf8'))
 regional=json.loads(p.read_text(encoding='utf8'))
 p.write_text(json.dumps(base|regional,ensure_ascii=False,indent=1),encoding='utf8')
