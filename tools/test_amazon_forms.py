"""Verify worksheet drift detection on temporary copies of the prepared inputs."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]


class DraftChecks(unittest.TestCase):
    def test_check_detects_changes_without_writing(self):
        with tempfile.TemporaryDirectory() as temp:
            base = Path(temp)
            for pattern in (
                "tools/amazon_forms.py",
                "app/src/main/assets/locales.txt",
                "app/src/main/java/com/presentavio/Store.kt",
                "app/build.gradle.kts",
                "deliverables/amazon.sdktester.json",
                "deliverables/Amazon-submission.*",
                "deliverables/store-assets/metadata/*.json",
            ):
                for source in ROOT.glob(pattern):
                    dest = base / source.relative_to(ROOT)
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copyfile(source, dest)
            command = [sys.executable, str(base / "tools/amazon_forms.py"), "--check"]
            subprocess.run(command, check=True)
            for file, old, new, error in [
                ("deliverables/Amazon-submission.csv", "Presentavio", "Other", "Stale"),
                ("deliverables/Amazon-submission.html", "Presentavio", "Other", "Stale"),
                ("app/build.gradle.kts", "1.2.6", "0.0.0", "Worksheet Version"),
                ("deliverables/amazon.sdktester.json", "ENTITLED", "OTHER", "product type"),
                ("app/src/main/java/com/presentavio/Store.kt", "presentavio_premium_lifetime", "other", "SKU"),
            ]:
                with self.subTest(file=file):
                    path = base / file
                    original = path.read_bytes()
                    changed = original.replace(old.encode(), new.encode())
                    self.assertNotEqual(original, changed)
                    try:
                        path.write_bytes(changed)
                        result = subprocess.run(command, capture_output=True, text=True)
                        self.assertNotEqual(result.returncode, 0)
                        self.assertIn(error, result.stderr)
                        self.assertEqual(changed, path.read_bytes())
                    finally:
                        path.write_bytes(original)


if __name__ == "__main__":
    unittest.main()
