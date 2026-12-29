"""Check the original, app-window-only PNGs before store upload."""
import argparse
import hashlib
from pathlib import Path

from PIL import Image


def verify(root, locales):
    expected = {f"{tag}/0{i}.png" for tag in locales for i in range(1, 9)}
    found = {path.relative_to(root).as_posix() for path in root.rglob("*.png")}
    if found != expected:
        raise ValueError(f"Unexpected or missing captures: {sorted(found ^ expected)}")
    entries = []
    for tag in locales:
        seen = set()
        for i in range(1, 9):
            relative = f"{tag}/0{i}.png"
            path = root / relative
            with Image.open(path) as image:
                if image.format != "PNG" or image.size not in {(1920, 1200), (1200, 1920)}:
                    raise ValueError(f"Invalid format or dimensions: {relative}")
                image.load()
                small = image.convert("RGB").resize((120, 120))
                if small.getcolors(maxcolors=31) is not None:
                    raise ValueError(f"Possible empty frame: {relative}")
                if small.tobytes() in seen:
                    raise ValueError(f"Duplicate frame: {relative}")
                seen.add(small.tobytes())
            entries.append(f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {relative}")
    return entries


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--manifest", type=Path)
    args = parser.parse_args()
    tags = Path("app/src/main/assets/locales.txt").read_text().split()
    hashes = verify(args.directory, tags)
    if args.manifest:
        args.manifest.write_text("\n".join(hashes) + "\n", encoding="utf8")
    print(f"Verified {len(hashes)} app-window PNGs for {len(tags)} locales.")
