"""Inspect Android-authored report exports. Requires PyMuPDF for independent PDF checks."""
from pathlib import Path
import pymupdf as fitz
import csv,json
base=Path('deliverables/examples')
titles=['Rehearsal performance','Presentation timing','Speaking pace analysis','Filler word analysis','Pause analysis','Rehearsal comparison','Practice progress','Practice objectives','Interview summary','Audience simulation summary']
evidence=[]
for n,title in enumerate(titles,1):
 root=base/f'report-{n}'
 txt=root.with_suffix('.txt').read_text(encoding='utf8')
 with root.with_suffix('.csv').open(encoding='utf-8-sig',newline='') as f:
  rows=list(csv.reader(f))
 assert all(len(row)==2 for row in rows)
 assert all(not cell.lstrip().startswith(tuple('=+-@')) for row in rows for cell in row)
 assert rows[0]==['Presentavio',title] and title in txt
 full=[]
 with fitz.open(root.with_suffix('.pdf')) as doc:
  assert len(doc)>0
  for page in doc:
   text=page.get_text()
   assert 'Presentavio' in text and f'Page  {page.number+1}'.replace('  ',' ') in ' '.join(text.split()),(title,text[:95])
   assert all(-1<=x0<x1<=596 and -1<=y0<y1<=843 for x0,y0,x1,y1,*_ in page.get_text('words')),title
   full.append(text)
   if page.number==0 and n in [1,6,9,10]:page.get_pixmap(matrix=fitz.Matrix(1,1)).save(str(Path('.work')/f'preview-{n}.png'))
 joined=' '.join(full)
 assert 'SECRET' not in (joined+txt+str(rows))
 assert 'Today I want' not in (joined+txt+str(rows))
 assert 'Measurements' in joined,title
 evidence.append(dict(report=title,pages=len(full),csv_rows=len(rows),private_text_absent=True))
 print(n,title,len(full),len(rows))
Path('verification/report-checks.json').write_text(json.dumps(evidence,indent=2),encoding='utf8')
