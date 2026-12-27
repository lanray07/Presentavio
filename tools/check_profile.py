"""Check that the application startup rules reach the profile compiler and both APKs."""
from pathlib import Path
from zipfile import ZipFile
import zlib

rules = set(Path("app/src/main/baseline-prof.txt").read_text(encoding="utf8").splitlines())
assert any("MainActivity;->onCreate(" in rule for rule in rules)
for build in ("app/build", "app/build/legacy32"):
    root = Path(build)
    inputs = root/"intermediates/combined_art_profile/release/compileReleaseArtProfile/baseline-prof.txt"
    combined = set(inputs.read_text(encoding="utf8").splitlines())
    missing = sorted(rules - combined)
    assert not missing, (build, missing[:5])
    profile = root/"intermediates/binary_art_profile/release/compileReleaseArtProfile/baseline.prof"
    with ZipFile(root/"outputs/apk/release/app-release-unsigned.apk") as apk:
        data = apk.read("assets/dexopt/baseline.prof")
        assert profile.read_bytes() == data
        assert apk.read("assets/dexopt/baseline.profm").startswith(b"prm\x00")
        assert data[:8] == b"pro\x00010\x00" and data[8] > 0
        assert int.from_bytes(data[13:17], "little") == len(data)-17
        assert int.from_bytes(data[9:13], "little") == len(zlib.decompress(data[17:]))
    print("PASS", build, len(rules), "app profile rules and", len(data), "compiled bytes")
