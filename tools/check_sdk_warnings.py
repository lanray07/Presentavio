"""Fail release checks if R8 reports broken verifier metadata or Amazon SDK warnings."""
from pathlib import Path
import re
import sys


def verify(log):
    if "BUILD SUCCESSFUL" not in log or ":app:minifyReleaseWithR8" not in log:
        raise ValueError("Missing successful minified release task")
    matches = [line for line in log.splitlines() if re.search(
        r"stack map table|stackmaptable|(?:warning:|^w:).*amazon-appstore-sdk",
        line, re.IGNORECASE)]
    if matches:
        raise ValueError(f"Review {len(matches)} SDK or verifier diagnostics")
    return True


if __name__ == "__main__":
    for filename in sys.argv[1:]:
        verify(Path(filename).read_text(encoding="utf-8-sig"))
        print("PASS", Path(filename).name, "no Amazon or stack map warnings")
