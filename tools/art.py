from PIL import Image,ImageDraw
from pathlib import Path
root=Path('deliverables/brand-assets')
res=Path('app/src/main/res/drawable-nodpi')
im=Image.open(root/'lifestyle.png')
for i in range(10):
 x=i%5*im.width//5;y=i//5*im.height//2
 im.crop((x+3,y+3,x+im.width//5-3,y+im.height//2-3)).convert('RGB').save(res/f'scene{i}.webp',quality=91)
for adaptive in (True,False):
 im=Image.new('RGBA',(1024,1024),'#152c3e' if not adaptive else (0,0,0,0))
 d=ImageDraw.Draw(im)
 d.rounded_rectangle((132,176,892,732),92,outline='#ddefe8',width=54)
 d.line((512,712,512,840),fill='#ddefe8',width=54)
 d.rounded_rectangle((347,814,677,866),26,fill='#ddefe8')
 for i,h in enumerate([45,103,163,85,42]):
  x=278+i*117
  d.rounded_rectangle((x-34,454-h,x+34,454+h),34,fill='#efbc71' if i==2 else '#55c5b2')
 if adaptive:
  layer=Image.new('RGBA',im.size);layer.paste(im.resize((710,710)),(157,157));layer.save(res/'foreground.png')
 else:
  im.save(root/'master.png');im.resize((512,512)).save(res/'logo.png')
  for s in (114,512): im.resize((s,s)).convert('RGB').save(root/f'icon{s}.png')
