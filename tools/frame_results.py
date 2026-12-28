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


def drawn_times(raw):
    # On Fire OS the first duration includes activity startup. The optional
    # parenthesized total uses a different start point, so keep them separate.
    events = [line for line in raw.splitlines() if 'Fully drawn com.presentavio.studio/' in line]
    if len(events) != 4 or len(set(events)) != 4:
        raise ValueError("Missing or repeated Fire fully drawn events")
    times = []
    for event in events:
        match = re.search(r'MainActivity: \+(?:(\d+)s)?(?:(\d+)ms)?(?: |$)', event)
        if not match or not any(match.groups()):
            raise ValueError("Invalid Fire duration")
        times.append(int(match[1] or 0) * 1000 + int(match[2] or 0))
    return times


def collect(sustained=False):
    fire, emulator = {}, {}
    for tag, version in [("before","1.2.5"),("after","1.2.6")]:
        sessions = []
        for round_id in ("A","D") if tag == "before" else ("B","C"):
            name = ("sustained19-" if sustained else "fire19-") + round_id
            raw = read(name)
            assert "versionName="+version in raw and "KFTRWI" in raw
            assert "pageBytes=4096" in raw and "INSTRUMENTATION_CODE: -1" in raw
            assert "speech=PASS" in raw and "reader=PASS" in raw
            assert "Cleanup verified" in read(name+"-run")
            if tag == "after":
                assert "amazonApi=PASS" in raw
            launch = [int(x) for x in re.findall("TotalTime: (\\d+)",raw)]
            assert len(launch) == 4
            windows = samples(raw)
            if sustained:
                gaps = re.findall(r'gaps25ms=(\d+)', raw)
                assert len(gaps) == len(windows)
                for window, count in zip(windows, gaps):
                    assert window["frames"] >= 3000 and int(count) <= window["frames"]
                    window["gaps25ms"] = int(count)
            sessions.append(dict(launchMs=launch,fullyDrawnMs=drawn_times(raw),windows=windows))
        combined = summary([w for s in sessions for w in s["windows"]])
        combined["medianLaunchMs"]=median(v for s in sessions for v in s["launchMs"])
        combined["medianFullyDrawnMs"]=median(v for s in sessions for v in s["fullyDrawnMs"])
        fire[version] = dict(sessions=sessions, summary=combined)
        if sustained:
            combined["gaps25ms"] = sum(w["gaps25ms"] for s in sessions for w in s["windows"])
            print(version,"sustained Fire",combined)
            continue
        raw = read("frames-"+tag)
        assert "versionName="+version in raw and "OK (1 test)" in raw
        data = samples(raw)
        elapsed,distance = re.search(r"measuredMs=(\d+) distance=([.\d]+)",raw).groups()
        emulator[version] = dict(windows=data, summary=summary(data), elapsedMs=int(elapsed), distancePx=float(distance))
        print(version, "Fire",combined,"AVD",summary(data))
    if sustained:
        return dict(fire=fire, device="Amazon KFTRWI, API 28, arm64-v8a, 4096-byte pages",
                    method="Matched test-signed releases in order 1.2.5, 1.2.6, 1.2.6, 1.2.5. Each scrolled 180 sentences for three one-minute windows after a three-second warmup. Durations in microseconds. over16ms counts FrameMetrics.TOTAL_DURATION over 16,666,667 ns. gaps25ms counts consecutive intended vsync timestamps more than 25 ms apart.",
                    limits="Neither metric is actual display presentation time. A slow frame can arrive without a gap. Lost callbacks may cause apparent gaps. Window percentiles summarized by median.")
    return dict(fire=fire, emulator=emulator, device="Amazon KFTRWI, Android API 28, arm64-v8a, 4096-byte pages",
                method="Fresh test-signed release installs in order 1.2.5, 1.2.6, 1.2.6, 1.2.5. Each used four force-stopped launches, including first open, then synthetic English transcription and the same 45-sentence script. Three seconds of scrolling before three 12-second windows per session. FrameMetrics.TOTAL_DURATION. Values are microseconds. over16ms counts frames over 16,666,667 ns.",
                limits="Window percentiles summarized by median, not pooled. Frame duration is not presentation latency. Initial display includes the brand view. Fully drawn uses Android's first reported duration for the destination and initial library. Emulator runs used debug builds with a 500-sentence fixture, 100 dp/s and software rendering at different times. No purchase or microphone use during timing.")


if __name__=="__main__":
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("--sustained", action="store_true")
    long_run = parser.parse_args().sustained
    name = "sustained" if long_run else "frames"
    Path(f"verification/{name}-1.2.6.json").write_text(json.dumps(collect(long_run),indent=2)+"\n",encoding="utf8")
