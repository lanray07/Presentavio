"""Exercise the same manifest and asset guards as the signed release check."""
import hashlib
import io
import unittest
from unittest.mock import patch
from zipfile import ZipFile

from check_apk import AMAZON_KEY, PERMISSIONS, check_assets, check_manifest, check_backup_rules


class CandidateTests(unittest.TestCase):
    badging = """package: name='com.presentavio.studio' versionCode='16' versionName='1.2.6'
sdkVersion:'26'
targetSdkVersion:'36'
launchable-activity: name='com.presentavio.MainActivity'
""" + "".join(f"uses-permission: name='{name}'\n" for name in PERMISSIONS)
    tree = """E: application
  A: android:fullBackupContent(0x010104eb)=(type 0x12)0x0
  A: android:allowBackup(0x01010280)=(type 0x12)0x0
  A: android:usesCleartextTraffic(0x010104ec)=(type 0x12)0x0
  E: receiver (line=58)
    A: android:name(0x01010003)="com.amazon.device.iap.ResponseReceiver"
    A: android:permission(0x01010006)="com.amazon.inapp.purchasing.Permission.NOTIFY"
    A: android:exported(0x01010010)=(type 0x12)0xffffffff
"""

    def test_profile_is_specific_to_each_release(self):
        check_manifest(self.badging, self.tree, False)
        legacy = self.badging.replace("'16'", "'14'").replace("1.2.6", "1.2.6-legacy32")
        check_manifest(legacy, self.tree, True)
        for badging in (legacy, self.badging.replace("36", "35"),
                        self.badging.replace("com.presentavio.studio", "another.package"),
                        self.badging + "application-debuggable"):
            with self.assertRaises(ValueError):
                check_manifest(badging, self.tree, False)

    def test_both_backup_modes_must_exclude_every_domain(self):
        domains = "root file database sharedpref external device_root device_file device_database device_sharedpref"
        rules = "".join(f'E: exclude (line=3)\n A: domain="{domain}"\n A: path="."\n'
                        for domain in domains.split())
        tree = f"E: cloud-backup (line=1)\n{rules}E: device-transfer (line=2)\n{rules}"
        check_backup_rules(tree)
        for broken in (tree.replace("device-transfer", "other"),
                       tree.replace('domain="database"', 'domain="file"', 1),
                       tree.replace('path="."', 'path="cache"')):
            with self.assertRaises(ValueError):
                check_backup_rules(broken)

    def test_extra_permissions_rejected(self):
        for kind in ("uses-permission", "uses-permission-sdk-23"):
            with self.assertRaises(ValueError):
                check_manifest(self.badging + kind + ": name='android.permission.INTERNET'", self.tree, False)

    def test_unsafe_manifest_rejected(self):
        for tree in (self.tree.replace("0x0\n", "0xffffffff\n"),
                     self.tree.replace("allowBackup", "unknown"),
                     self.tree.replace("usesCleartextTraffic", "unknown"),
                     self.tree.replace("NOTIFY", "OTHER"),
                     self.tree.replace("0xffffffff", "0x0"),
                     self.tree + "A: android:testOnly(0x01010272)=(type 0x12)0xffffffff"):
            with self.assertRaises(ValueError):
                check_manifest(self.badging, tree, False)

    def assets(self, data=b"model", require=False, extras=None):
        model = {"bytes": 5, "sha256": hashlib.sha256(b"model").hexdigest()}
        with ZipFile(io.BytesIO(), "w") as archive:
            archive.writestr("assets/en.zip", data)
            for name, value in (extras or {}).items():
                archive.writestr(name, value)
            return check_assets(archive, model, require)

    def test_key_required_only_for_production(self):
        self.assertFalse(self.assets())
        with self.assertRaises(ValueError):
            self.assets(require=True)
        pem = b"-----BEGIN PUBLIC KEY-----\r\ndGVz\r\ndA==\r\n-----END PUBLIC KEY-----\r\n"
        with patch("check_apk.AMAZON_KEY_SHA256", hashlib.sha256(b"test").hexdigest()):
            self.assertTrue(self.assets(require=True, extras={AMAZON_KEY: pem}))

    def test_wrong_app_key_and_invalid_encoding_are_rejected(self):
        for value in (b"dGVzdA==", b"!bad!"):
            pem = b"-----BEGIN PUBLIC KEY-----\n" + value + b"\n-----END PUBLIC KEY-----"
            with self.subTest(value=value), self.assertRaises(ValueError):
                self.assets(require=True, extras={AMAZON_KEY: pem})

    def test_forbidden_or_empty_assets(self):
        for name, value in [(AMAZON_KEY, b" "), ("test.PEM", b"PRIVATE KEY"),
                            ("assets/qa.WAV", b"x"), ("assets/debug.jks", b"x")]:
            with self.assertRaises(ValueError):
                self.assets(extras={name: value})

    def test_wrong_model_even_when_size_matches(self):
        for data in (b"other", b""):
            with self.assertRaises(ValueError):
                self.assets(data)


if __name__ == "__main__":
    unittest.main()
