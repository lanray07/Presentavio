from pathlib import Path
import json,csv
assets=Path('app/src/main/assets')
base=Path('deliverables')
notes=dict(row.split('|',1) for row in Path('tools/notes-1.2.txt').read_text(encoding='utf8').splitlines())
issues=[['locale','source','text','reason']]
for tag in (assets/'locales.txt').read_text().split():
 lang=tag.split('-')[0]
 path=assets/(tag+'.json')
 d=json.loads((path if path.exists() else assets/(lang+'.json')).read_text(encoding='utf8'))
 for k,v in d.items():
  if lang!='en' and k==v:issues.append([tag,k,v,'shared or untranslated text'])
 path=base/'store-assets/metadata'/(tag+'.json')
 data=json.loads(path.read_text(encoding='utf8'))
 data['releaseNotes']=notes.get(tag,notes[lang]).replace('practise','practice') if tag=='en-US' else notes.get(tag,notes[lang])
 data['features']=[d[k] for k in ['Speech studio','Build a rehearsal','Audience questions','Teleprompter','Speaking progress']]
 path.write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf8')
with (base/'translation-review.csv').open('w',encoding='utf8',newline='') as f:csv.writer(f).writerows(issues)
print('Draft listing updates for 19 locales and',len(issues)-1,'identical strings for review')
