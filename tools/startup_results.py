"""Compare repeated cold process launches. Never infer interactivity from first frame alone."""
import csv
import json
import re
from pathlib import Path
from statistics import median

def timings(groups):
    runs = {}
    for group, version in groups:
        with Path(f'.work/startup-{group}.csv').open(encoding='utf-8-sig') as f:
            rows = list(csv.DictReader(f))
        assert len(rows) == 6
        assert all(r['version'] == version and r['pageBytes'] == '4096' for r in rows)
        numbers = [{k:int(float(row[k])) for k in ('launchMs','lastFrameAfterFirstMs','frames','janky')} for row in rows]
        for record in numbers:
            assert record['launchMs'] > 0 and record['lastFrameAfterFirstMs'] >= 0
            record['lastFrameEstimateMs'] = record['launchMs'] + record['lastFrameAfterFirstMs']
        runs[version] = dict(samples=numbers,
                             medianLaunchMs=median(r['launchMs'] for r in numbers),
                             medianLastFrameEstimateMs=median(r['lastFrameEstimateMs'] for r in numbers),
                             totalFrames=sum(r['frames'] for r in numbers),
                             janky=sum(r['janky'] for r in numbers))
        drawn = Path(f'.work/startup-drawn-{group}.log')
        if version == '1.2.2' and drawn.is_file():
            samples = [int(seconds or 0)*1000 + int(ms or 0)
                       for seconds,ms in re.findall(r'MainActivity: \+(?:(\d+)s)?(?:(\d+)ms)?', drawn.read_text(encoding='utf-8-sig'))]
            assert len(samples) == 6 and min(samples)>0
            runs[version].update(fullyDrawnMs=samples, medianFullyDrawnMs=median(samples))
        print(version, {k:v for k,v in runs[version].items() if k != 'samples'})
    return runs

runs = timings([('original','1.2.1'), ('updated','1.2.2')])
first = timings([('first-current','1.2.2'), ('first-previous','1.2.1')]) if Path('.work/startup-first-current.csv').exists() else None
release = timings([('current','1.2.2'), ('previous','1.2.1')])
evidence = dict(device='Same muted Android API 36 x86_64 AVD, 4 KiB, 1280 x 800, software graphics',
                method='One warm-up per debug version. Six am start -S -W cold process launches each. Five seconds of idle time before gfxinfo framestats. App data preserved.',
                limits='The last completed frame estimate adds the observed frame span to TotalTime. It is not time to first interaction. Emulator timings include host load, shader and JIT effects. No physical-device claim.',
                runs=runs,
                releaseMethod='Unsigned release builds signed locally with the Android debug key for test only. Explicit ProfileInstaller broadcast and speed-profile compilation before warm-up. Same sampling protocol in reverse order, 1.2.2 first.',
                initialRelease=first,
                profileNotes='Initial 1.2.2 profile covered application methods. The final one also includes observed AndroidX and Kotlin startup paths. Both release pairs were tested in the same order.',
                release=release)
Path('verification/startup.json').write_text(json.dumps(evidence,indent=2)+'\n',encoding='utf8')
