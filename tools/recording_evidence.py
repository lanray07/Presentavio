"""Validate the real two-hour Android run independently of generated WAV fixtures."""
import csv
import json
import re
from pathlib import Path


def verify(log, rows):
    if 'OK (1 test)' not in log:
        raise ValueError('No successful Android endurance test')
    values = {k:int(v) for k,v in re.findall(r'(durationMs|wallMs|checkpoints|bytes)=(\d+)',log)}
    return validate_measurements(values, rows)


def validate_measurements(values, rows):
    """Check timing and PCM continuity for both live and archived measurements."""
    if values.get('durationMs') != 7_200_000 or values.get('bytes') != 230_400_044:
        raise ValueError('Unexpected final duration or WAV size')
    if values.get('wallMs',0) < 7_190_000 or values.get('checkpoints',0) < 479:
        raise ValueError('Missing real-time capture or checkpoints')
    samples = [{k:int(v) for k,v in r.items() if k != 'processPssKB' or int(v)>0} for r in rows]
    if len(samples)<100 or samples[-1]['pcmFrames']<350_000:
        raise ValueError('Incomplete independent file measurements')
    for prev, current in zip(samples,samples[1:]):
        if current['elapsedSeconds'] <= prev['elapsedSeconds'] or current['pcmFrames'] <= prev['pcmFrames']:
            raise ValueError('Unexpected clock or sample discontinuity')
    if any(r['fileBytes'] != 44 + 640*r['pcmFrames'] for r in samples):
        raise ValueError('Incomplete PCM frame in snapshot')
    pss = [r['processPssKB'] for r in samples if 'processPssKB' in r]
    return dict(values, frames=360000, observedPssRangeKB=[min(pss),max(pss)] if pss else None,
                samples=samples, status='PASS')


def physical_capture(log):
    required = ['Verified installed APK after capture', 'Cleanup verified',
                'INSTRUMENTATION_CODE: -1']
    if not all(marker in log for marker in required):
        raise ValueError('Incomplete Fire test or cleanup')
    def field(name, pattern):
        values = re.findall(r'^' + name + '=(' + pattern + ')$', log, re.M)
        if len(values) != 1:
            raise ValueError('Missing or ambiguous ' + name)
        return values[0]
    rows = [dict(elapsedSeconds=t,pcmFrames=n,fileBytes=size)
            for t,n,size in re.findall(r'^INSTRUMENTATION_STATUS: sample=(\d+),(\d+),(\d+)$', log, re.M)]
    result = verify(log, rows)
    result.update(version=field('versionName', r'\d+\.\d+\.\d+'),
                  apkSha256=field('apkSha256','[0-9a-f]{64}'),
                  pageBytes=int(field('pageBytes',r'\d+')),api=int(field('sdk',r'\d+')),
                  device='Amazon KFTRWI, physical microphone, AudioRecord, 16 kHz mono PCM.',
                  limits='Test-signed debug build on USB power. File size samples are taken on-device. No acoustic quality or battery-life inference. Test audio and temporary packages removed.')
    return result


if __name__ == '__main__':
    import argparse
    parser=argparse.ArgumentParser()
    parser.add_argument('--fire-log', type=Path)
    parser.add_argument('--version')
    parser.add_argument('--page-bytes',type=int)
    parser.add_argument('--serial',default='emulator-5590')
    parser.add_argument('--apk-sha256')
    args=parser.parse_args()
    if args.fire_log:
        result=physical_capture(args.fire_log.read_text(encoding='utf-8-sig'))
        Path('verification/recording-2h.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf8')
        print('Verified Fire two-hour recording and cleanup',result['version'])
        raise SystemExit(0)
    if not args.version or not args.page_bytes:
        parser.error('Emulator validation requires --version and --page-bytes')
    log=Path(f'.work/endurance-{args.serial}.log').read_text(encoding='utf-8-sig')
    with Path('.work/recording7200.csv').open(encoding='utf-8-sig') as f:
        result=verify(log,csv.DictReader(f))
    if args.apk_sha256:
        if not re.fullmatch('[a-f0-9]{64}', args.apk_sha256):
            raise ValueError('Invalid APK digest')
        result['apkSha256'] = args.apk_sha256
    result.update(version=args.version,pageBytes=args.page_bytes,
                  device='Muted Android 36 tablet emulator. Actual AudioRecord, 16 kHz mono PCM.',
                  limits='No physical microphone or battery measurement. PSS observations are samples, not a continuous peak. Android instrumentation deletes its temporary recording after verification.')
    Path('verification/recording-2h.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf8')
    print('Verified real-time two-hour take', {k:v for k,v in result.items() if k!='samples'})

