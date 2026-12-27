import requests,zipfile,io,pathlib,concurrent.futures
d=pathlib.Path('.work/models')
def download(i):
 l=i['to_code']
 if (d/l).exists():return
 if i['from_code']!='en' or l not in 'es fr de it pt nl pl sv ja hi ar tr id'.split():return
 try:
  r=requests.get(i['links'][0],timeout=120);r.raise_for_status()
  with zipfile.ZipFile(io.BytesIO(r.content)) as z:
   for f in z.namelist():
    if '/model/' in f or f.endswith(('.model','.spm','metadata.json')): z.extract(f,d/l)
  print(l,len(r.content),flush=True)
 except Exception as e:print(l,e,flush=True)
with concurrent.futures.ThreadPoolExecutor(3) as t:list(t.map(download,requests.get('https://raw.githubusercontent.com/argosopentech/argospm-index/main/index.json').json()))

