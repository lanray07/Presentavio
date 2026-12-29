"""Validate every effective catalog, including content selected by practice mode."""
import json
from pathlib import Path

base = Path("app/src/main/assets")


def unique(pairs):
    result = dict(pairs)
    if len(result) != len(pairs):
        raise ValueError("Duplicate translation key")
    return result


def read(name):
    return json.loads((base / name).read_text(encoding="utf8"), object_pairs_hook=unique)


ref = read("en.json")
locales = (base / "locales.txt").read_text().split()
assert len(locales) == len(set(locales)) == 19
modes = read("modes.json")
assert len(modes) == len({m["name"] for m in modes}) == 10
exercises = [task for mode in modes for task in mode["tasks"]]
assert all(len(m["tasks"]) == 10 and len(m["questions"]) >= 2 for m in modes)
for mode in modes:
    for key in [mode["name"], mode["guide"], *mode["tasks"], *mode["questions"]]:
        assert key in ref, key

for tag in locales:
    # Model.t loads one complete JSON file. Merging a regional file into
    # the base here would hide missing translations at runtime.
    code = tag if (base / (tag + ".json")).exists() else tag.split("-")[0]
    data = read(code + ".json")
    missing = [key for key in ref if not data.get(key, "").strip()]
    if missing:
        raise ValueError((tag, missing[:5]))
    assert len({data[key].strip().casefold() for key in exercises}) == 100, tag
    assert len({data[m["name"]].strip().casefold() for m in modes}) == 10, tag
print(len(locales), "locales with", len(ref), "nonempty entries, 10 modes and 100 distinct exercises each")
