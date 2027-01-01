import unittest

from reader_percentiles import parse, summarize


class ReaderPercentilesTest(unittest.TestCase):
    def test_nearest_rank_and_threshold(self):
        result = summarize([[16_666_667] * 19, [20_000_000]])
        self.assertEqual(result["p95ns"], 16_666_667)
        self.assertEqual(result["slowPercent"], 5)
        self.assertEqual(result["frames"], 20)

    def test_export_must_match_all_three_windows(self):
        text = "INSTRUMENTATION_RESULT: reader=PASS\nINSTRUMENTATION_RESULT: frameNs="
        text += ",".join(["12000000"] * 150) + "\n"
        for i in range(3):
            text += (f"INSTRUMENTATION_RESULT: window{i}=frames=50 over16ms=0 "
                     "p50us=12000 p95us=12000 lost=0\n")
        self.assertEqual(len(parse(text)), 150)
        for bad in ("lost=0", "p95us=12000", "over16ms=0", "reader=PASS", "frameNs="):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                parse(text.replace(bad, bad + "1" if bad != "reader=PASS" else "failed", 1))


if __name__ == "__main__":
    unittest.main()
