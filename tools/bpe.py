from translate import *
from subword_nmt.apply_bpe import BPE
import re,ctranslate2 as ct
for l in ['id','pl']:
 path=next(Path('.work/models/'+l).glob('*/model'))
 b=BPE((path.parent/'bpe.model').open(encoding='utf8'))
 model=ct.Translator(str(path),device='cpu',compute_type='int8',intra_threads=2)
 tokens=[b.process_line(re.sub(r'([^\w\s])',r' \1 ',k)).split() for k in keys]
 out=model.translate_batch(tokens,beam_size=2,max_batch_size=24,max_decoding_length=90)
 d={k:re.sub(r' ([.,!?])',r'\1',' '.join(r.hypotheses[0]).replace('@@ ','')).strip() or k for k,r in zip(keys,out)}
 save(l,d);print(l,len(d),flush=True)

