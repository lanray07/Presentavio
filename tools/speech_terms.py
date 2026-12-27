from pathlib import Path
import json
rows=[x.split('|') for x in Path('tools/speech-terms.txt').read_text(encoding='utf8').splitlines()]
terms={k:dict(zip(rows[0][1:],v,strict=True)) for k,*v in rows}
for path in Path('app/src/main/assets').glob('*.json'):
 lang=path.stem.split('-')[0]
 if lang not in terms:continue
 data=json.loads(path.read_text(encoding='utf8'))
 data.update(terms[lang])
 path.write_text(json.dumps(data,ensure_ascii=False,indent=1),encoding='utf8')
