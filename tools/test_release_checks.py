"""Regression cases for the release log guard and frame measurements."""
from io import StringIO
from unittest import TestCase, main

from check_lint import verify as verify_lint
from check_sdk_warnings import verify
from frame_results import drawn_times, samples, summary


class ReleaseChecks(TestCase):
    clean = "> Task :app:minifyReleaseWithR8\nBUILD SUCCESSFUL in 30s"
    window = "frames=720 over16ms=7 p50us=9000 p95us=12100 lost=1\n"

    def test_lint_gate_requires_a_clean_report(self):
        template = '<issues format="6" by="lint 8.11.1">{}</issues>'
        verify_lint(StringIO(template.format("")))
        for severity in ("Warning", "Error", "Fatal"):
            with self.subTest(severity=severity), self.assertRaisesRegex(ValueError, "UsableSpace"):
                issue = f'<issue id="UsableSpace" severity="{severity}"/>'
                verify_lint(StringIO(template.format(issue)))
        with self.assertRaises(ValueError):
            verify_lint(StringIO("<testsuite/>"))

    def test_success_requires_release_optimizer(self):
        self.assertTrue(verify(self.clean))
        for incomplete in self.clean.splitlines():
            with self.assertRaises(ValueError):
                verify(incomplete)

    def test_fire_drawn_events_exclude_parenthesized_total(self):
        events = [f'{i} Fully drawn com.presentavio.studio/com.presentavio.MainActivity: +{time} (total +300ms)'
                  for i, time in enumerate(('1s5ms','522ms','1s','497ms'))]
        self.assertEqual(drawn_times('\n'.join(events)), [1005,522,1000,497])
        with self.assertRaises(ValueError):
            drawn_times('\n'.join([events[0]] * 4))

    def test_successful_build_with_diagnostics_is_rejected(self):
        for message in ("WARNING: R8: Invalid stack map table",
                        "Missing StackMapTable", "WARNING: amazon-appstore-sdk.jar"):
            with self.subTest(message=message), self.assertRaises(ValueError):
                verify(message + "\n" + self.clean)

    def test_frame_summary_retains_slow_frames_and_lost_callbacks(self):
        rows = samples(self.window * 2 + self.window.replace("12100", "50000"))
        self.assertEqual(summary(rows), dict(frames=2160, over16ms=21, lost=3,
                                             medianOfP50us=9000, medianOfP95us=12100))

    def test_missing_or_impossible_window_fails(self):
        for invalid in ("", self.window.replace("720", "0"),
                        self.window.replace("12100", "8000"),
                        self.window.replace("lost=1", "")):
            with self.subTest(window=invalid), self.assertRaises(AssertionError):
                samples(self.window * 2 + invalid)


if __name__ == "__main__":
    main()
