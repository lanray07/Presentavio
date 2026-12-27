"""Report every cold launch in balanced order, without excluding slow samples."""
import csv
import json
import re
from pathlib import Path
from statistics import median

def compare(base):
    order = ["1.2.1","1.2.2","1.2.3","1.2.3","1.2.2","1.2.1"]
    runs = {}
    for group,version in enumerate(order,1):
        tag = f"pair-{group}"
        with (base/f"startup-{tag}.csv").open(encoding="utf-8-sig") as f:
            rows = list(csv.DictReader(f))
        assert len(rows) == 4
        times = []
        if version != "1.2.1":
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
        if version != "1.2.1":
            data["medianFullyDrawnMs"] = median(x["fullyDrawnMs"] for x in samples)
        data["frames"] = sum(x["frames"] for x in samples)
        data["janky"] = sum(x["janky"] for x in samples)
        print(version,{k:v for k,v in data.items() if k != "samples"})
    faster = (runs["1.2.3"]["medianLaunchMs"] < min(runs[v]["medianLaunchMs"] for v in ("1.2.1","1.2.2"))
              and runs["1.2.3"]["medianFullyDrawnMs"] < runs["1.2.2"]["medianFullyDrawnMs"])
    return dict(order=order, runs=runs, startupComparison="PASS" if faster else "FAIL",
                method="Same API 36 x86_64 4 KiB emulator. Software graphics, preserved app data. Locally test-signed release copies. Install and compile speed-profile, one warm-up then four am start -S -W cold starts per group. Five seconds settled before gfxinfo.",
                limits="Initial display includes the loading view. Fully drawn requires the destination composition and initial library. 1.2.1 lacks this signal. Emulator timings include host load. Physical devices and frame pacing need separate testing.")

if __name__=="__main__":
    result = compare(Path(".work"))
    Path("verification/startup-1.2.3.json").write_text(json.dumps(result,indent=2)+"\n",encoding="utf8")
