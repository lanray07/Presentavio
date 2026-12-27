from pathlib import Path
import sys,json,csv
sys.path.insert(0,'.work/lib')
a=Path('app/src/main/assets')
lines=Path('tools/exercises.txt').read_text(encoding='utf8').strip().splitlines()
assert len(lines)==110 and len(set(lines))==110
keys=list(dict.fromkeys(Path('tools/copy.txt').read_text(encoding='utf8').strip().split('|')+[s for line in lines for s in line.split('|') if not s.isdigit()]))
locales='en-GB en-US en-AU es-ES es-419 fr-FR fr-CA de-DE it-IT pt-BR pt-PT nl-NL pl-PL sv-SE ja-JP hi-IN ar tr-TR id-ID'.split()
modes=[x.split('|') for x in lines[::11]]
(a/'modes.json').write_text(json.dumps([dict(name=m[0],guide=m[1],questions=m[2:4],seconds=int(m[4]),tasks=lines[i*11+1:i*11+11]) for i,m in enumerate(modes)]))
(a/'locales.txt').write_text(' '.join(locales))
def save(lang,d):
 (a/(lang+'.json')).write_text(json.dumps(d,ensure_ascii=False,indent=1),encoding='utf8')
save('en',{k:k for k in keys})
if '--run' in sys.argv:
 import sentencepiece as sp,ctranslate2 as ct
 for l in dict.fromkeys(x.split('-')[0] for x in locales[3:]):
  try:
   path=next(Path('.work/models/'+l).glob('*/model'))
   tok=sp.SentencePieceProcessor(model_file=str(next(path.parent.glob('*.model'))))
   model=ct.Translator(str(path),device='cpu',compute_type='int8',intra_threads=2)
   out=model.translate_batch(tok.encode(keys,out_type=str),beam_size=2,max_batch_size=24,max_decoding_length=90)
   d={k:''.join(r.hypotheses[0]).replace('▁',' ').strip() or k for k,r in zip(keys,out)}
   save(l,d);print(l,len(d),flush=True)
  except Exception as e:print(l,e,flush=True)
