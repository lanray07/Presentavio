import unittest
from recording_evidence import verify


class DurationGate(unittest.TestCase):
    def setUp(self):
        self.log = 'OK (1 test)\ndurationMs=7200000 wallMs=7200500 checkpoints=480 bytes=230400044'
        self.rows = [dict(elapsedSeconds=i*60, pcmFrames=i*3000, fileBytes=44+i*3000*640,
                          processPssKB=0) for i in range(1,120)]

    def test_valid(self):
        self.assertEqual(verify(self.log,self.rows)['frames'],360000)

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
