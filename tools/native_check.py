"""Fail closed on unexpected ABIs, missing speech dependencies or invalid ELF loads."""
import argparse
import struct
import zipfile
from pathlib import Path

MODERN = {"arm64-v8a": (2, 183), "x86_64": (2, 62)}
LEGACY = {"armeabi-v7a": (1, 40), "x86": (1, 3)}


def inspect(data, expected, page):
    if data[:4] != b"\x7fELF" or data[5] != 1:
        raise ValueError("not a little-endian ELF")
    if (data[4], struct.unpack_from("<H", data, 18)[0]) != expected:
        raise ValueError("wrong ABI")
    wide = data[4] == 2
    start = struct.unpack_from("<Q" if wide else "<I", data, 32 if wide else 28)[0]
    size, count = struct.unpack_from("<HH", data, 54 if wide else 42)
    if size != (56 if wide else 32) or start + count * size > len(data):
        raise ValueError("invalid program headers")
    alignments = []
    for i in range(count):
        off = start + i * size
        if struct.unpack_from("<I", data, off)[0] != 1:
            continue
        if wide:
            _, _, offset, va, _, filesz, memsz, align = struct.unpack_from("<II6Q", data, off)
        else:
            _, offset, va, _, filesz, memsz, _, align = struct.unpack_from("<8I", data, off)
        if align < page or align & (align - 1) or (va - offset) % align:
            raise ValueError(f"PT_LOAD {i} offset={offset} va={va} align={align} required={page}")
        if filesz > memsz or offset + filesz > len(data):
            raise ValueError("invalid segment bounds")
        alignments.append(align)
    if not alignments:
        raise ValueError("no PT_LOAD segments")
    return min(alignments)


def check(apk, legacy=False):
    abis, page = (LEGACY, 4096) if legacy else (MODERN, 16384)
    required = {f"lib/{abi}/lib{lib}.so" for abi in abis for lib in ("vosk", "jnidispatch")}
    seen = set()
    errors = []
    with zipfile.ZipFile(apk) as z:
        for entry in z.infolist():
            name = entry.filename
            if not name.endswith(".so"):
                continue
            try:
                root, abi, _ = name.split("/")
                if root != "lib" or abi not in abis or name in seen:
                    raise ValueError("unexpected or duplicate library")
                seen.add(name)
                align = inspect(z.read(entry), abis[abi], page)
                print(name, align, "PASS", f"required={page}")
            except (ValueError, IndexError, struct.error) as error:
                errors.append(f"{name} FAIL {error}")
    errors.extend("missing " + name for name in sorted(required - seen))
    if errors:
        raise SystemExit("\n".join(errors))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--legacy32", action="store_true", help="4 KiB compatibility build only")
    args = parser.parse_args()
    check(args.apk, args.legacy32)
