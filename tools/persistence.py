import xml.etree.ElementTree as ET,re,time,subprocess
def adb(*args):
 return subprocess.check_output(['adb','-s','emulator-5590','shell',*map(str,args)],timeout=25)
def nodes():
 time.sleep(.6)
 adb('uiautomator','dump','/sdcard/presentavio.xml')
 return list(ET.fromstring(adb('cat','/sdcard/presentavio.xml')).iter('node'))
def click(label,field=None):
 for attempt in range(2):
  ns=nodes()
  matches=[n for n in ns if n.attrib['text']==label] if field is None else [n for n in ns if n.attrib['class']=='android.widget.EditText'][field:field+1]
  if matches:
   x,y,r,b=map(int,re.findall(r'\d+',matches[0].attrib['bounds']))
   adb('input','tap',(x+r)//2,(y+b)//2)
   print('tap',label,flush=True);return
 raise RuntimeError([n.attrib['text'] for n in ns][:40])
click('Scripts')
click('New script')
for i,val in enumerate(['GardenQA','Test%sgarden%sspeech']):
 click('field',i)
 adb('input','text',val)
 time.sleep(.4)
 adb('input','keyevent','111')
click('Save')
time.sleep(2)
adb('am','force-stop','com.presentavio.studio')
adb('am','start','-W','-n','com.presentavio.studio/com.presentavio.MainActivity')
click('Scripts')
click('GardenQA')
assert any('Test garden speech' in n.attrib['text'] for n in nodes())
print('PASS script content after process restart',flush=True)
click('Delete')
click('Delete')
print('Delete requested',flush=True)
