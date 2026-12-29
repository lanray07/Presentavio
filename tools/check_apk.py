"""Inspect the actual release APK without signing, uploading or reading private keys."""
import argparse
import base64
import hashlib
import json
import os
import re
import subprocess
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
AMAZON_KEY = "assets/AppstoreAuthenticationKey.pem"
# SHA-256 of the decoded public key from Presentavio's Amazon App Setup.
AMAZON_KEY_SHA256 = "28ffc61f6033192e6d82a30d6fa10db65dfa313d9321f20b8e96f09ab65d3f37"
PERMISSIONS = {
    "android.permission.RECORD_AUDIO",
    "android.permission.POST_NOTIFICATIONS",
    "com.presentavio.studio.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}


def check_manifest(badging, tree, legacy):
    code, version = ("14", "1.2.6-legacy32") if legacy else ("17", "1.2.6")
    expected = f"package: name='com.presentavio.studio' versionCode='{code}' versionName='{version}'"
    if not any(line.startswith(expected) for line in badging.splitlines()):
        raise ValueError("Unexpected application ID or version")
    if not {"sdkVersion:'26'", "targetSdkVersion:'36'"} <= set(badging.splitlines()):
        raise ValueError("Unexpected min or target SDK")
    if "launchable-activity: name='com.presentavio.MainActivity'" not in badging:
        raise ValueError("Missing launcher")
    names = set(re.findall(r"^uses-permission[^:]*: name='([^']+)'", badging, re.M))
    if names != PERMISSIONS:
        raise ValueError(f"Permission mismatch: {sorted(names ^ PERMISSIONS)}")
    if "application-debuggable" in badging:
        raise ValueError("Debuggable release")
    for flag in ("allowBackup", "fullBackupContent", "usesCleartextTraffic", "testOnly", "debuggable"):
        values = re.findall(rf"android:{flag}\(.*?\)=\(type 0x12\)(\S+)", tree)
        if not values and flag in ("testOnly", "debuggable"):
            continue
        if values != ["0x0"]:
            raise ValueError(f"Release must disable {flag}")
    public = {
        ("activity", "com.presentavio.MainActivity"): [],
        ("receiver", "com.amazon.device.iap.ResponseReceiver"): ["com.amazon.inapp.purchasing.Permission.NOTIFY"],
        ("receiver", "androidx.profileinstaller.ProfileInstallReceiver"): ["android.permission.DUMP"],
    }
    reminder = ("receiver", "com.presentavio.ReminderReceiver")
    seen = set()
    for block in re.split(r"(?m)^\s*E: ", tree):
        kind = block.partition(" ")[0]
        if kind not in {"activity", "activity-alias", "receiver", "service", "provider"}:
            continue
        names = re.findall(r'android:name\([^)]+\)="([^"]+)"', block)
        if len(names) != 1 or (kind, names[0]) in seen:
            raise ValueError(f"Missing or duplicate {kind} identity")
        component = (kind, names[0])
        seen.add(component)
        exported = re.findall(r"android:exported\([^)]+\)=\(type 0x12\)(\S+)", block)
        permissions = re.findall(r'android:permission\([^)]+\)="([^"]+)"', block)
        if component in public:
            if exported != ["0xffffffff"] or permissions != public[component]:
                raise ValueError(f"Incorrectly protected component: {component}")
        elif exported != ["0x0"]:
            raise ValueError(f"Expected private component: {component}")
    missing = (set(public) | {reminder}) - seen
    if missing:
        raise ValueError(f"Missing required components: {sorted(missing)}")


def check_assets(apk, model, require_key=False):
    names = apk.namelist()
    if len(names) != len(set(names)):
        raise ValueError("Duplicate archive entry")
    for name in names:
        if name.lower().endswith((".wav", ".p12", ".jks", ".keystore", ".key", ".env")):
            raise ValueError(f"Unexpected asset: {name}")
        if name.lower().endswith(".pem") and b"PRIVATE KEY" in apk.read(name):
            raise ValueError("Private key in APK")
    if apk.getinfo("assets/en.zip").file_size != model["bytes"]:
        raise ValueError("Wrong English model size")
    digest = hashlib.sha256()
    with apk.open("assets/en.zip") as data:
        for block in iter(lambda: data.read(1024 * 1024), b""):
            digest.update(block)
    if digest.hexdigest() != model["sha256"]:
        raise ValueError("Wrong English model digest")
    if AMAZON_KEY in names:
        lines = apk.read(AMAZON_KEY).strip().splitlines()
        if (len(lines) < 3 or lines[0] != b"-----BEGIN PUBLIC KEY-----"
                or lines[-1] != b"-----END PUBLIC KEY-----"):
            raise ValueError("Invalid Amazon public key PEM")
        key = base64.b64decode(b"".join(lines[1:-1]), validate=True)
        if hashlib.sha256(key).hexdigest() != AMAZON_KEY_SHA256:
            raise ValueError("Amazon public key does not match Presentavio")
    elif require_key:
        raise ValueError("Missing Amazon app public key")
    return AMAZON_KEY in names


def check_backup_rules(tree):
    expected = {"root", "file", "database", "sharedpref", "external",
                "device_root", "device_file", "device_database", "device_sharedpref"}
    sections = re.split(r"E: (cloud-backup|device-transfer) ", tree)
    if len(sections) != 5 or set(sections[1::2]) != {"cloud-backup", "device-transfer"}:
        raise ValueError("Missing cloud or device-transfer rules")
    for name, entries in zip(sections[1::2], sections[2::2]):
        exclusions = set()
        for block in entries.split("E: exclude ")[1:]:
            domain = re.search(r'A: domain="([^"]+)"', block)
            if domain and 'A: path="."' in block:
                exclusions.add(domain[1])
        if expected != exclusions:
            raise ValueError(f"Missing exclusions in {name}: {sorted(expected - exclusions)}")


def check_catalog_assets(archive, assets):
    # Region tags can use base-language files. check_catalog.py validates resolution.
    required = {"locales.txt", "modes.json", "speech-packs.json", "NOTICE.txt", "Apache-2.0.txt"}
    for name in sorted(required | {p.name for p in assets.glob("*.json")}):
        path = f"assets/{name}"
        if path not in archive.namelist() or archive.read(path) != (assets / name).read_bytes():
            raise ValueError(f"Missing or outdated packaged asset: {name}")


def check_payload(candidate, unsigned):
    """Compare uncompressed entries. Signature verification runs separately."""
    def entries(archive):
        names = archive.namelist()
        if len(names) != len(set(names)):
            raise ValueError("Duplicate archive entry")
        return set(names)

    with ZipFile(candidate) as output, ZipFile(unsigned) as source:
        expected, actual = entries(source), entries(output)
        added = actual - expected
        if expected - actual or any(not re.fullmatch(
                r"META-INF/(MANIFEST\.MF|[\w-]{1,8}\.(SF|RSA|DSA|EC))", name)
                for name in added):
            raise ValueError("APK entry list changed during signing")
        for name in sorted(expected):
            with source.open(name) as before, output.open(name) as after:
                while True:
                    chunk = before.read(1024 * 1024)
                    if chunk != after.read(1024 * 1024):
                        raise ValueError(f"APK entry changed during signing: {name}")
                    if not chunk:
                        break
        return len(expected)


def inspect_apk(path, legacy=False, require_key=False):
    sdk = os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"]
    aapt = Path(sdk) / "build-tools/36.0.0" / ("aapt.exe" if os.name == "nt" else "aapt")

    def dump(kind, *args):
        return subprocess.check_output([aapt, "dump", kind, path, *args], encoding="utf8")

    manifest = dump("xmltree", "AndroidManifest.xml")
    check_manifest(dump("badging"), manifest, legacy)
    # Release optimization can rename the resource path, so resolve the packaged ID.
    ref = re.search(r"android:dataExtractionRules\([^)]+\)=@(0x[0-9a-f]+)", manifest)
    if not ref:
        raise ValueError("No data extraction rules in manifest")
    resources = subprocess.check_output([aapt, "dump", "--values", "resources", path], encoding="utf8")
    file = re.search(rf'(?m)^\s*resource {ref[1]} .*:xml/data_extraction_rules:.*\n\s*\(string\d+\) "([^"]+)"', resources)
    if not file:
        raise ValueError("Unable to resolve backup exclusions")
    check_backup_rules(dump("xmltree", file[1]))
    model = json.loads((ROOT / "app/src/main/assets/speech-packs.json").read_text(encoding="utf8"))["en"]
    with ZipFile(path) as archive:
        present = check_assets(archive, model, require_key)
        check_catalog_assets(archive, ROOT / "app/src/main/assets")
    print(path, "PASS manifest and assets. Amazon key:", "matches Presentavio" if present else "missing, engineering only")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--legacy32", action="store_true")
    parser.add_argument("--require-key", action="store_true")
    parser.add_argument("--unsigned-input", type=Path)
    args = parser.parse_args()
    inspect_apk(args.apk, args.legacy32, args.require_key)
    if args.unsigned_input:
        print(check_payload(args.apk, args.unsigned_input), "entries match unsigned input")
