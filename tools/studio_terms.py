"""Generate a separate translation layer using the existing offline Argos packages."""
import sys,re,json
from pathlib import Path
sys.path.insert(0,'.work/lib')
import ctranslate2 as ct,sentencepiece as sp
from subword_nmt.apply_bpe import BPE
a=Path('app/src/main/assets')
keys=list(dict.fromkeys(Path('tools/studio-terms.txt').read_text(encoding='utf8').strip().split('|')))
for l in 'en es fr de it pt nl pl sv ja hi ar tr id'.split():
 path=a/(l+'.json')
 d=json.loads(path.read_text(encoding='utf8'))
 todo=[key for key in keys if not d.get(key)]
 if not todo:continue
 if l=='en':d.update({key:key for key in todo})
 else:
  base=next(Path('.work/models/'+l).glob('*/model'))
  bpe=l in ('id','pl')
  if bpe:
   b=BPE((base.parent/'bpe.model').open(encoding='utf8'))
   words=[b.process_line(re.sub(r'([^\w\s])',r' \1 ',k)).split() for k in todo]
  else:
   tok=sp.SentencePieceProcessor(model_file=str(next(base.parent.glob('*.model'))))
   words=tok.encode(todo,out_type=str)
  model=ct.Translator(str(base),device='cpu',compute_type='int8',intra_threads=2)
  for key,r in zip(todo,model.translate_batch(words,beam_size=2,max_batch_size=24,max_decoding_length=54)):
   translated=(' '.join(r.hypotheses[0]).replace('@@ ','') if bpe else ''.join(r.hypotheses[0]).replace('▁',' ')).strip()
   d[key]=re.sub(r' ([.,!?])',r'\1',translated) if translated and '<unk>' not in translated and len(translated)<4*len(key)+30 else key
  del model
 path.write_text(json.dumps(d,indent=1,ensure_ascii=False),encoding='utf8')
 print(l,len(todo),flush=True)
