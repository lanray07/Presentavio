"""Inspect ELF PT_LOAD alignment inside Android packages without requiring an NDK."""
import struct,sys,zipfile
from pathlib import Path
apk=Path(sys.argv[1])
with zipfile.ZipFile(apk) as z:
 for name in sorted(z.namelist()):
  if not name.endswith('.so'): continue
  data=z.read(name)
  assert data[:4]==b'\x7fELF' and data[5]==1
  wide=data[4]==2
  start=struct.unpack_from('<Q' if wide else '<I',data,32 if wide else 28)[0]
  size,count=struct.unpack_from('<HH',data,54 if wide else 42)
  loads=[]
  for i in range(count):
   offset=start+i*size
   if struct.unpack_from('<I',data,offset)[0]==1:
    loads.append(struct.unpack_from('<Q' if wide else '<I',data,offset+(48 if wide else 28))[0])
  assert loads
  print(name, min(loads), 'PASS' if min(loads)>=16384 else 'FAIL')
  if wide and min(loads)<16384: sys.exit('64-bit image has insufficient alignment')

