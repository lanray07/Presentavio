"""Exercise release catalog validation against isolated edits."""
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest


class CatalogTests(unittest.TestCase):
    def test_reader_translation_regressions(self):
        checker = Path(__file__).resolve().with_name("check_catalog.py")
        assets = Path("app/src/main/assets")
        with tempfile.TemporaryDirectory() as tmp:
            copy = Path(tmp) / assets
            shutil.copytree(checker.parents[1] / assets, copy)
            for locale, key, replacement, error in (
                ("id", "Recent scripts", "Skrip baru @-@ baru ini", "Translation token"),
                ("tr", "Volume", "Volume Volume Volume", "Repeated label"),
                ("ja", "Vibration", "振動振動", "Repeated label"),
                ("fr", "Resume", "Resume", "Untranslated control"),
                ("ar", "Add 30 seconds", "إضافة ٣ ثوانٍ", "Incorrect timer extension"),
                ("it", "Over target", None, "Ambiguous labels"),
                ("ar", "Use at least 12 characters. Keep this password safe.",
                 "استخدم ٨ أحرف على الأقل", "Incorrect password length"),
                ("de", "Use at least 12 characters. Keep this password safe.",
                 "1 bis 2 Zeichen", "Incorrect password length"),
                ("ja", "Backup restored", "新しいコピーとして復元", "Ambiguous labels"),
                ("ja", "Purchase not completed", "購入完了", "Purchase failure reads as success"),
                ("es", "Purchase restored", "Compra pendiente", "Ambiguous labels"),
                ("it", "Transcript source", "Trascrizione", "Ambiguous labels"),
                ("tr", "Confirm transcript", "Onaylı Onay Onay Onay", "Repeated transcript word"),
                ("de", "Review transcript", "Review Transkript", "English transcript action"),
                ("hi", "Corrected transcripts", "Corrected transcript", "English transcript action"),
                ("es", "Fillers per minute", "Fillers por minuto", "English filler label"),
                ("it", "Average pause", "Pausa più lunga", "Ambiguous labels"),
                ("ar", "Remove section", "إضافة قسم", "Ambiguous labels"),
                ("fr", "Save goal", "Modifier l’objectif", "Ambiguous labels"),
                ("ar", "Unlock all practice modes, unlimited local recordings and scripts, comparisons and PDF reports.",
                 "تقارير قوات الدفاع الشعبي", "Missing PDF format"),
                ("ar", "Favourite", "Favourite", "Untranslated control"),
                ("tr", "Replay section", "Bölümü döngüye al", "Ambiguous labels"),
            ):
                with self.subTest(locale=locale, key=key):
                    path = copy / (locale + ".json")
                    original = path.read_bytes()
                    data = json.loads(original)
                    data[key] = replacement or data["Target reached"]
                    path.write_text(json.dumps(data), encoding="utf8")
                    result = subprocess.run(
                        [sys.executable, str(checker)], cwd=tmp, capture_output=True
                    )
                    path.write_bytes(original)
                    self.assertNotEqual(0, result.returncode)
                    self.assertIn(error.encode(), result.stderr)


if __name__ == "__main__":
    unittest.main()
