"""Check engineering APKs and localized draft metadata without publishing anything."""
import json
import re
from pathlib import Path
from zipfile import ZipFile

root = Path("deliverables")
android = root / "android"
manifest = (android / "manifest.log").read_text(encoding="utf-8-sig")
assert "name='com.presentavio.studio' versionCode='15' versionName='1.2.6'" in manifest
assert "application-debuggable" not in manifest
permissions = set(re.findall(r"uses-permission: name='([^']+)'", manifest))
assert permissions == {
    "android.permission.RECORD_AUDIO",
    "android.permission.POST_NOTIFICATIONS",
    "com.presentavio.studio.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}, permissions

for name in ("debug", "release-unsigned", "legacy32-unsigned"):
    with ZipFile(android / f"Presentavio-{name}.apk") as apk:
        for entry in apk.namelist():
            assert not entry.lower().endswith((".wav", ".p12", ".jks", ".keystore", ".key", ".env")), entry
            if entry.lower().endswith(".pem"):
                assert b"PRIVATE KEY" not in apk.read(entry), entry
        assert apk.getinfo("assets/en.zip").file_size == 41205931
print("PASS release permissions, version and packaged asset checks")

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
