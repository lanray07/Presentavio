"""Produce shareable frame timing evidence without tablet identifiers or private text."""
import json
import re
from pathlib import Path
from statistics import median


def read(name):
    return (Path(".work") / (name + ".log")).read_text(encoding="utf-8-sig")


def samples(text):
    result = []
    for record in text.splitlines():
        if "p95us=" in record:
            fields = dict(re.findall(r"(frames|over16ms|p50us|p95us|lost)=(\d+)", record))
            assert len(fields) == 5
            row = {k:int(v) for k,v in fields.items()}
            assert 0 <= row["over16ms"] <= row["frames"] and 0 < row["p50us"] <= row["p95us"]
            result.append(row)
    assert len(result) == 3
    return result


def summary(windows):
    return dict(frames=sum(x["frames"] for x in windows),
                over16ms=sum(x["over16ms"] for x in windows),
                lost=sum(x["lost"] for x in windows),
                medianOfP50us=median(x["p50us"] for x in windows),
                medianOfP95us=median(x["p95us"] for x in windows))


def collect():
    fire, emulator = {}, {}
    for tag, version in [("before","1.2.4"),("after","1.2.5")]:
        sessions = []
        for round_id in ("A","D") if tag == "before" else ("B","C"):
            name = "fire18-" + round_id
            raw = read(name)
            assert "versionName="+version in raw and "KFTRWI" in raw
            assert "pageBytes=4096" in raw and "INSTRUMENTATION_CODE: -1" in raw
            assert "speech=PASS" in raw and "reader=PASS" in raw
            assert "Cleanup verified" in read(name+"-run")
            if tag == "after":
                assert "amazonApi=PASS" in raw
            launch = [int(x) for x in re.findall("TotalTime: (\\d+)",raw)]
            assert len(launch) == 4
            sessions.append(dict(launchMs=launch,windows=samples(raw)))
        combined = summary([w for s in sessions for w in s["windows"]])
        combined["medianLaunchMs"]=median(v for s in sessions for v in s["launchMs"])
        fire[version] = dict(sessions=sessions, summary=combined)
        raw = read("frames-"+tag)
        assert "versionName="+version in raw and "OK (1 test)" in raw
        data = samples(raw)
        elapsed,distance = re.search(r"measuredMs=(\d+) distance=([.\d]+)",raw).groups()
        emulator[version] = dict(windows=data, summary=summary(data), elapsedMs=int(elapsed), distancePx=float(distance))
        print(version, "Fire",combined,"AVD",summary(data))
    return dict(fire=fire, emulator=emulator, device="Amazon KFTRWI, Android API 28, arm64-v8a, 4096-byte pages",
                method="Fresh test-signed release installs in order 1.2.4, 1.2.5, 1.2.5, 1.2.4. Each used four force-stopped launches, including first open, then synthetic English transcription and the same 45-sentence script. Three seconds of scrolling before three 12-second windows per session. FrameMetrics.TOTAL_DURATION. Values are microseconds. over16ms counts frames over 16,666,667 ns.",
                limits="Window percentiles summarized by median, not pooled. Frame duration is not presentation latency. The emulator used debug builds with a 500-sentence fixture, 100 dp/s and software rendering. Do not compare absolute timings between devices. No production transaction or real microphone test on the tablet.")


if __name__=="__main__":
    Path("verification/frames-1.2.5.json").write_text(json.dumps(collect(),indent=2)+"\n",encoding="utf8")
