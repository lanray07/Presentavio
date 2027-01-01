"""Pool short ReleaseSmoke runs made with -e reader yes -e exportFrames yes."""
import argparse
import json
import re
from pathlib import Path


def parse(text):
    if "INSTRUMENTATION_RESULT: reader=PASS" not in text.splitlines():
        raise ValueError("Incomplete reader test")
    data = re.findall(r"^INSTRUMENTATION_RESULT: frameNs=([0-9,]+)$", text, re.M)
    if len(data) != 1:
        raise ValueError("Expected one frame export")
    frames = [int(n) for n in data[0].split(",")]
    windows = re.findall(r"^INSTRUMENTATION_RESULT: window(\d+)=(.*)$", text, re.M)
    if [i for i, _ in windows] != ["0", "1", "2"]:
        raise ValueError("Expected three short windows")
    start = 0
    for i, line in windows:
        fields = {k: int(v) for k, v in re.findall(r"(\w+)=(\d+)", line)}
        count = fields["frames"]
        sample = frames[start:start + count]
        # Cross-check the driver's sorted per-window values before pooling.
        if (count < 50 or fields["lost"] or len(sample) != count or min(sample) <= 0
                or sample != sorted(sample)
                or fields["over16ms"] != sum(n > 16_666_667 for n in sample)
                or fields["p50us"] != sample[count // 2] // 1000
                or fields["p95us"] != sample[count * 95 // 100] // 1000):
            raise ValueError(f"Lost or inconsistent frame data for window {i}")
        start += count
    if start != len(frames):
        raise ValueError("Unexpected extra samples")
    return frames


def summarize(runs):
    ordered = sorted(n for run in runs for n in run)
    count = len(ordered)
    slow = sum(n > 16_666_667 for n in ordered)
    return {
        "frames": count, "over16ms": slow,
        "slowPercent": round(100 * slow / count, 2),
        "callbacksPerSecond": round(count / (36 * len(runs)), 2),
        "p50ns": ordered[(count - 1) // 2],
        "p95ns": ordered[(95 * count + 99) // 100 - 1],
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("logs", nargs="+", type=Path, help="One log per install of the same APK")
    args = parser.parse_args()
    runs = [parse(path.read_text(encoding="utf-8-sig")) for path in args.logs]
    print(json.dumps({"method": "Nearest rank across all valid frames in 36-second runs",
                      "runs": [summarize([run]) for run in runs], "pooled": summarize(runs)}, indent=2))
