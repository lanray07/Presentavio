"""Report every cold launch in balanced order, without excluding slow samples."""
import csv
import json
import re
from pathlib import Path
from statistics import median

def compare(base):
    order = ["1.2.4","1.2.5","1.2.5","1.2.4"]
    runs = {}
    for group,version in enumerate(order,1):
        tag = f"pair-{group}"
        with (base/f"startup-{tag}.csv").open(encoding="utf-8-sig") as f:
            rows = list(csv.DictReader(f))
        assert len(rows) == 4
        times = []
        log = (base/f"startup-drawn-{tag}.log").read_text(encoding="utf-8-sig")
        times = [1000*int(s or 0)+int(ms or 0) for s,ms in
                 re.findall(r"MainActivity: \+(?:(\d+)s)?(?:(\d+)ms)?", log)]
        assert len(times) == 4 and min(times)>0
        samples = runs.setdefault(version, {"samples":[]})["samples"]
        for i,row in enumerate(rows):
            assert row["version"] == version and int(row["pageBytes"]) == 4096
            sample = {name:int(row[name]) for name in ("launchMs","frames","janky")}
            assert sample["launchMs"]>0 and 0 <= sample["janky"] <= sample["frames"]
            sample["group"] = group
            if times:
                sample["fullyDrawnMs"] = times[i]
            samples.append(sample)
    for version,data in runs.items():
        samples = data["samples"]
        data["medianLaunchMs"] = median(x["launchMs"] for x in samples)
        data["medianFullyDrawnMs"] = median(x["fullyDrawnMs"] for x in samples)
        data["frames"] = sum(x["frames"] for x in samples)
        data["janky"] = sum(x["janky"] for x in samples)
        print(version,{k:v for k,v in data.items() if k != "samples"})
    faster = all(runs["1.2.5"][key] < runs["1.2.4"][key]
                 for key in ("medianLaunchMs","medianFullyDrawnMs"))
    return dict(order=order, runs=runs, startupComparison="PASS" if faster else "FAIL",
                method="Same API 36 x86_64 4 KiB emulator. Software graphics, preserved app data. Locally test-signed release copies. Install and compile speed-profile, one warm-up then four am start -S -W cold starts per group. Five seconds settled before gfxinfo.",
                limits="Initial display includes the loading view. Fully drawn requires the destination composition and initial library. Emulator timings include host load. Physical devices and frame pacing need separate testing.")

if __name__=="__main__":
    result = compare(Path(".work"))
    Path("verification/startup-1.2.5.json").write_text(json.dumps(result,indent=2)+"\n",encoding="utf8")
