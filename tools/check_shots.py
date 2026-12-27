from pathlib import Path
from PIL import Image, ImageChops
from collections import Counter
from hashlib import sha256
from csv import DictReader
import json
root=Path('deliverables/store-assets')
tags=Path('app/src/main/assets/locales.txt').read_text().split()
contact=Image.new('RGB',(8*196,19*122))
redo=[]
hashes={}
for row,tag in enumerate(tags):
 for i in range(1,9):
  path=root/'raw'/tag/f'0{i}.png'
  item=tag+'_'+str(i)
  if not path.exists():redo.append(item);continue
  im=Image.open(path).convert('RGB')
  assert im.size==(1280,800)
  # Reject a known Android System UI dialog, even over a mostly light page.
  if sum(n for n,color in (im.crop((380,320,900,490)).getcolors(90000) or []) if color==(238,237,244))>55000:redo.append(item)
  h=sha256(im.crop((0,24,1280,744)).tobytes()).hexdigest()
  if h in hashes and hashes[h].split('_')[-1]!=str(i):redo.append(item)
  hashes[h]=item
  c=Counter({color:n for n,color in im.resize((128,80)).getcolors(10240)})
  navy=c[(21,44,62)]
  if (i==5 and navy<2500) or (i==1 and navy<150) or (i not in [1,5] and navy>300) or len(c)<75:redo.append(item)
  contact.paste(im.resize((196,122)),((i-1)*196,row*122))
contact.save('.work/overview.png')
print('redo',sorted(set(redo)))
Path('.work/redo.txt').write_text(','.join(sorted(set(redo))))
