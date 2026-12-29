from translate import *
from store_copy import apply_store_copy
import re
root=Path('deliverables')
store=root/'store-assets'/'metadata'
store.mkdir(exist_ok=True,parents=True)
terms=[row.strip().split('|') for row in Path('tools/terms.txt').read_text(encoding='utf8').splitlines()]
def write(path,data):
 path.write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf8')
def sheet(path,rows):
 with path.open('w',encoding='utf-8-sig',newline='') as f:csv.writer(f).writerows(rows)
header=['id','mode','title','prompt','objective','prep_seconds','response_seconds','follow_up','reflection','difficulty','locale','version']
rows=[header]
for i,m in enumerate(modes):
 for j,p in enumerate(lines[i*11+1:i*11+11]):
  rows.append([f'PV-{i+1:02}-{j+1:02}',m[0],p[:50],p,m[1],30,int(m[4]),m[2],m[3],1+j//4,'en-GB',1])
sheet(root/'CONTENT_MANIFEST.csv',rows)
termsmap={l:dict(zip(terms[0][1:],t)) for l,*t in terms[1:]}
for line in Path('tools/glossary.txt').read_text(encoding='utf8').splitlines():
 l,*pairs=line.split('|');termsmap[l].update(dict(k.split('=',1) for k in pairs))
notices=[r.split('|') for r in Path('tools/notices.txt').read_text(encoding='utf8').splitlines()]
for l,*t in notices[1:]:termsmap[l].update(dict(zip(notices[0][1:],t,strict=True)))
ad=['Prepare a presentation','Record your next talk','Review your speaking pace','Practise job interviews','Read your script aloud','Audience questions','Review your progress','Voice commands']
caps=['Speech studio','Start rehearsal','Words per minute','Job interview','Teleprompter','Audience questions','Speaking progress','Voice commands']
matrix=[['locale','keys','nonempty','identical_to_english','human_review','file_transcription','voice_commands','speech_output','segmentation','filler_review','listing_approval']]
issues=[]
for tag in locales:
 l=tag.split('-')[0]
 path=a/(l+'.json')
 if not path.exists():print('Missing',tag);continue
 d=json.loads(path.read_text(encoding='utf8'))
 if l!='en':
  for k,v in termsmap[l].items():
   if k in d:d[k]=v
  for k,v in d.items():
   if re.search(r'(\b\w+\b[ ,]*)\1{4,}',v,re.I) or '<unk>' in v or len(v)>len(k)*4+20:
    issues.append([tag,k,v,'machine anomaly']);d[k]=k
  save(l,d)
 assert all(k in d and d[k].strip() and '%' not in d[k] for k in keys)
 if tag in ['en-US','pt-BR','fr-CA','es-419','en-AU']:
  updates={'en-US':{'Practise':'Practice','Practise job interviews':'Practice for job interviews','Practice modes':'Practice modes'},'pt-BR':{'Save':'Salvar','Saved scripts':'Textos salvos','Skip':'Pular','Next':'Próximo','Recording':'Gravando','Finish and save':'Terminar e salvar'},'fr-CA':{'Job interview':'Entrevue d’embauche'},'es-419':{'Job interview':'Entrevista laboral','Record':'Grabar'},'en-AU':{'Job interview':'Job interview'}}[tag]
  if tag=='en-US':updates.update({k:v.replace('practise','practice').replace('Practise','Practice').replace('neighbours','neighbors').replace('organise','organize') for k,v in d.items() if 'practise' in v.lower() or 'neighbours' in v or 'organise' in v})
  d.update(updates);save(tag,d)
 same=[k for k in keys if d[k]==k]
 if l!='en':issues.extend([[tag,k,k,'same as English'] for k in same])
 matrix.append([tag,len(keys),sum(bool(d[k]) for k in keys),len(same),'NOT TESTED','BLOCKED','device dependent','device dependent','BreakIterator','NOT TESTED','BLOCKED'])
 desc=d['Rehearse interviews and talks with a private recorder and adjustable teleprompter.']
 full='\n\n'.join(d[k] for k in ['Write your script and practise at your own pace. Record a take and listen back to selected sections. Add a transcript to estimate speaking pace and review repeated phrases.','Five recordings and three scripts are free.','Estimates use sound level and the text you provide. Background noise can affect results.'])
 assert len(desc.encode())<=2000 and len(full)<=4000
 write(store/(tag+'.json'),apply_store_copy(dict(locale=tag,title='Presentavio – '+d['Presentation practice'],shortDescription=desc,longDescription=full,features=[d[k] for k in caps[:5]],keywordCandidates=[d[k] for k in ['Public speaking','Teleprompter','Job interview','Script library','Words per minute','Presentation practice']],releaseNotes=d['First release with private rehearsals, scripts and playback.'],privacyDraft=d['Your recordings and text stay on this device unless you export them.']+' '+d['Your system speech service may send speech online. Only use it if you agree.'],support=d['For help, check microphone permission and available storage.'],screens=[dict(headline=d[k],caption=d[c]) for k,c in zip(ad,caps)])))
sheet(root/'LANGUAGE_SUPPORT_MATRIX.csv',matrix);sheet(root/'translation-review.csv',[['locale','source','text','reason']]+issues)
print('catalogs',len(matrix)-1,'keys',len(keys),'review flags',len(issues))


