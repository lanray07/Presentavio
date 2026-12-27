"""Maintainer tool. Review licenses, pins and native compatibility before enabling any new pack."""
import json,hashlib,zipfile,requests
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
Path('.work/asr').mkdir(parents=True,exist_ok=True)
def fetch(name):
    lang=name.split('-')[0]
    url='https://alphacephei.com/vosk/models/vosk-model-small-'+name+'.zip'
    path=Path('.work/asr/'+lang+'.zip')
    if not path.exists():
        r=requests.get(url,timeout=120)
        r.raise_for_status()
        path.write_bytes(r.content)
    with zipfile.ZipFile(path) as z:
        assert z.testzip() is None
        total=sum(i.file_size for i in z.infolist())
        assert any(i.endswith('am/final.mdl') for i in z.namelist())
    row=dict(id='vosk-model-small-'+name,bytes=path.stat().st_size,installed=total,sha256=hashlib.sha256(path.read_bytes()).hexdigest())
    print(lang,row,flush=True)
    return lang,row
def checked(name):
    try:return fetch(name)
    except Exception as e:print(name,e,flush=True);return None
with ThreadPoolExecutor(3) as pool:
    data=dict(filter(None,pool.map(checked,'en-us-0.15 es-0.42 fr-0.22 de-0.15 it-0.22 pl-0.22 nl-0.22 hi-0.22 tr-0.3 pt-0.3 ja-0.22'.split())))
Path('.work/proposed-speech-packs.json').write_text(json.dumps(data,indent=2))
