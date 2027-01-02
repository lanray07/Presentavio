"""Validate every effective catalog, including content selected by practice mode."""
import json
import re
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
    for key, value in data.items():
        label = value.strip().casefold()
        if "@-@" in label or "@@" in label:
            raise ValueError((tag, "Translation token", key))
        # Short joined syllables can be real words, e.g. Turkish "Durdur".
        if len(label) <= 100 and (
            re.fullmatch(r"(.{2,}?)(?:\s+\1)+", label)
            or re.fullmatch(r"(.{4,}?)(?:\1)+", label)
            or (tag == "ja-JP" and re.fullmatch(r"(.{2,}?)(?:\1)+", label))
        ):
            raise ValueError((tag, "Repeated label", key))
    premium = "Unlock all practice modes, unlimited local recordings and scripts, comparisons and PDF reports."
    if "PDF" not in data[premium].upper():
        raise ValueError((tag, "Missing PDF format", premium))
    for group in (("Add section", "Edit section", "Remove section", "Rehearse this section"),
                  ("New goal", "Edit goal", "Save goal"),
                  ("Encrypted backup", "Restore as new copies", "Backup restored"),
                  ("Average pause", "Longest pause", "Long pauses", "Pause analysis"),
                  ("Repeat section", "Stop repeating", "Replay section", "Reset"),
                  ("Export audio", "Export text", "Export report"),
                  ("Possible fillers", "Fillers per minute", "Filler dictionary", "Filler word analysis"),
                  ("Transcript", "Transcript source", "Import transcript", "Review transcript",
                   "Confirm transcript", "Replace transcript?", "No transcript", "Awaiting transcription"),
                  ("Store unavailable", "Purchase restored", "Purchase not completed",
                   "Purchase pending", "No purchase found"),
                  ("Within target", "Approaching target", "Target reached", "Over target"),
                  ("Pause", "Resume", "Restart"), ("Countdown", "Count up")):
        if len({data[key].strip().casefold() for key in group}) != len(group):
            raise ValueError((tag, "Ambiguous labels", group))
    # A former Japanese translation reported a completed purchase on failure.
    if tag == "ja-JP" and data["Purchase not completed"].strip() in ("購入完了", "購入が完了しました"):
        raise ValueError((tag, "Purchase failure reads as success"))
    for key in ("Transcript source", "Review transcript", "Confirm transcript",
                "Corrected transcripts", "Awaiting transcription"):
        label = data[key]
        if re.search(r"\b(\w+)(?:\s+\1){2,}\b", label, re.IGNORECASE):
            raise ValueError((tag, "Repeated transcript word", key))
        if not tag.startswith("en") and re.search(r"\b(Review|Corrected|Awaiting)\b", label, re.IGNORECASE):
            raise ValueError((tag, "English transcript action", key))
    for key, expected, error in (
        ("Add 30 seconds", 30, "Incorrect timer extension"),
        ("Use at least 12 characters. Keep this password safe.", 12, "Incorrect password length"),
    ):
        # Python int accepts decimal digits from Arabic and other scripts.
        if [int(n) for n in re.findall(r"\d+", data[key])] != [expected]:
            raise ValueError((tag, error))
    if not tag.startswith("en"):
        for key in ("Favourite", "Favourites", "Replay section", "Export audio", "Export text"):
            if data[key].strip().casefold() == ref[key].casefold():
                raise ValueError((tag, "Untranslated control", key))
        for key in ("Fillers per minute", "Filler dictionary", "Filler word analysis"):
            if re.search(r"\bfillers?\b", data[key], re.IGNORECASE):
                raise ValueError((tag, "English filler label", key))
        for key in ("Add 30 seconds", "Resume", "Within target", "Approaching target",
                    "Target reached", "Over target", "Start timer", "Pause timer"):
            if data[key].strip().casefold() == ref[key].casefold():
                raise ValueError((tag, "Untranslated control", key))
    assert len({data[key].strip().casefold() for key in exercises}) == 100, tag
    assert len({data[m["name"]].strip().casefold() for m in modes}) == 10, tag
print(len(locales), "locales with", len(ref), "nonempty entries, 10 modes and 100 distinct exercises each")
