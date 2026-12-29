import json
import unittest
from pathlib import Path

from recording_evidence import physical_capture, validate_measurements, verify


class DurationGate(unittest.TestCase):
    def setUp(self):
        self.log = 'OK (1 test)\ndurationMs=7200000 wallMs=7200500 checkpoints=480 bytes=230400044'
        self.rows = [dict(elapsedSeconds=i*60, pcmFrames=i*3000, fileBytes=44+i*3000*640,
                          processPssKB=0) for i in range(1,120)]

    def test_valid(self):
        self.assertEqual(verify(self.log,self.rows)['frames'],360000)

    def test_archived_two_hour_measurements(self):
        root = Path(__file__).resolve().parents[1] / 'verification'
        for filename, page_size in [('recording-2h.json', 4096), ('recording-16-emulator.json', 16384)]:
            with self.subTest(filename=filename):
                record = json.loads((root / filename).read_text(encoding='utf-8-sig'))
                self.assertEqual(record['pageBytes'], page_size)
                self.assertRegex(record['apkSha256'], '^[a-f0-9]{64}$')
                values = {k: record[k] for k in ('durationMs', 'wallMs', 'checkpoints', 'bytes')}
                measured = validate_measurements(values, record['samples'])
                for key in ('status', 'frames', 'observedPssRangeKB'):
                    self.assertEqual(record[key], measured[key])

    def test_hardware_trace_requires_cleanup_and_identity(self):
        meta = ['versionName=1.2.6', 'apkSha256=' + 'a' * 64, 'pageBytes=4096', 'sdk=28',
                'INSTRUMENTATION_CODE: -1', 'Verified installed APK after capture', 'Cleanup verified']
        samples = ['INSTRUMENTATION_STATUS: sample={elapsedSeconds},{pcmFrames},{fileBytes}'.format(**row)
                   for row in self.rows]
        log = '\n'.join(meta + samples + [self.log])
        result = physical_capture(log)
        self.assertEqual(result['version'], '1.2.6')
        self.assertEqual(len(result['samples']), len(samples))
        self.assertIsNone(result['observedPssRangeKB'])
        for marker in meta:
            with self.subTest(marker=marker), self.assertRaises(ValueError):
                physical_capture(log.replace(marker, ''))

    def test_failures(self):
        for old,new in [('7200000','120000'), ('7200500','120000'), ('480','10'),
                        ('230400044','230400040'), ('OK','FAIL')]:
            with self.assertRaises(ValueError):
                verify(self.log.replace(old,new),self.rows)
        with self.assertRaises(ValueError):
            verify(self.log,self.rows[:10])
        self.rows[50]['fileBytes'] -= 1
        with self.assertRaises(ValueError):
            verify(self.log,self.rows)
        self.rows[50]=self.rows[49]
        with self.assertRaises(ValueError):
            verify(self.log,self.rows)


if __name__ == '__main__':
    unittest.main()
