import struct
import unittest
from native_check import inspect, MODERN


class NativeGate(unittest.TestCase):
    def test_segment_checks(self):
        arm = MODERN["arm64-v8a"]
        data = bytearray(128)
        data[:6] = b"\x7fELF\x02\x01"
        struct.pack_into("<H", data, 18, 183)
        struct.pack_into("<Q", data, 32, 64)
        struct.pack_into("<HH", data, 54, 56, 1)
        struct.pack_into("<II6Q", data, 64, 1, 5, 0, 0, 0, 128, 128, 16384)
        self.assertEqual(16384, inspect(data, arm, 16384))
        for offset, value in [(112, 4096), (112, 20000), (80, 4096), (96, 129), (64, 0)]:
            invalid = data.copy()
            struct.pack_into("<Q", invalid, offset, value)
            with self.assertRaises(ValueError):
                inspect(invalid, arm, 16384)
        with self.assertRaises(ValueError):
            inspect(data, MODERN["x86_64"], 16384)


if __name__ == "__main__":
    unittest.main()
