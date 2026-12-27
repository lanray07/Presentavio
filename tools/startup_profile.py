"""Filter an ART text dump to observed release-relevant Presentavio startup methods."""
from pathlib import Path
import sys, re
dump = Path(sys.argv[1]).read_text(encoding='utf-8-sig').splitlines()
methods = set()
for line in dump:
    match = re.fullmatch(r'[HP]*S[HP]*(L(?:com/presentavio|androidx|kotlinx?)/[^;]+;->.+)', line)
    if match and not match[1].startswith('Lcom/presentavio/BuildConfig;'):
        methods.add(match[1])
if not any(x.startswith("Lcom/presentavio/MainActivity;->onCreate(") for x in methods):
    raise SystemExit("Missing activity startup. Capture fresh cold launches before updating.")
classes = {m.split('->')[0] for m in methods}
profile = sorted(classes) + ['HS' + m for m in sorted(methods)]
Path('app/src/main/baseline-prof.txt').write_text('\n'.join(profile)+'\n',encoding='utf8')
print(len(classes), 'classes and',len(methods),'startup methods')
