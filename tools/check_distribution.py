"""Check engineering APKs and localized draft metadata without publishing anything."""
import argparse
import json
from check_apk import check_assets, inspect_apk
from pathlib import Path
from zipfile import ZipFile

root = Path("deliverables")
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--android-dir', type=Path, default=root / 'android')
android = parser.parse_args().android_dir
inspect_apk(android / "Presentavio-release-unsigned.apk")
inspect_apk(android / "Presentavio-legacy32-unsigned.apk", legacy=True)
model = json.loads(Path("app/src/main/assets/speech-packs.json").read_text(encoding="utf8"))["en"]
with ZipFile(android / "Presentavio-debug.apk") as apk:
    check_assets(apk, model)

tags = Path("app/src/main/assets/locales.txt").read_text().split()
for tag in tags:
    listing = root / "store-assets" / "metadata" / f"{tag}.json"
    data = json.loads(listing.read_text(encoding="utf8"))
    assert tag == data["locale"]
    for field in ("title", "shortDescription", "longDescription", "releaseNotes"):
        assert data[field].strip(), (tag, field)
    for field in ("features", "keywordCandidates"):
        assert data[field] and all(text.strip() for text in data[field]), (tag, field)
    assert len(data["screens"]) == 8
    assert all(frame["headline"].strip() for frame in data["screens"])
print("PASS draft metadata completeness for", len(tags), "locales")
