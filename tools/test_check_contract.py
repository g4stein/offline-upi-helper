"""Regression tests for contract diagnostics; uses only the standard library."""

from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile
import xml.etree.ElementTree as ET

from check_contract import ANDROID, APP, apk_errors, app_sources, java_errors, manifest_errors

ROOT = Path(__file__).resolve().parents[1] / APP


class ManifestTests(unittest.TestCase):
    def setUp(self):
        self.manifest = ET.parse(ROOT / "AndroidManifest.xml").getroot()
        self.extraction = ET.parse(ROOT / "res/xml/data_extraction.xml").getroot()

    def test_valid_release_contract(self):
        self.assertEqual([], manifest_errors(self.manifest, self.extraction))

    def test_new_source_permission_errors(self):
        child = ET.SubElement(self.manifest, "uses-permission-sdk-23")
        child.set(ANDROID + "name", "android.permission.INTERNET")
        self.assertTrue(any("permission" in msg for msg in manifest_errors(self.manifest, self.extraction)))

    def test_added_exports_and_backup_errors(self):
        app = self.manifest.find("application")
        ET.SubElement(app, "provider", {ANDROID + "name": ".Example", ANDROID + "exported": "true"})
        app.set(ANDROID + "allowBackup", "true")
        self.extraction.remove(self.extraction.find("device-transfer"))
        errors = manifest_errors(self.manifest, self.extraction)
        for substring in ("component", "allowBackup", "device-transfer"):
            self.assertTrue(any(substring in msg for msg in errors))


class JavaTests(unittest.TestCase):
    def setUp(self):
        source = next((ROOT / "java").rglob("MainActivity.java"))
        self.source = source.read_text(encoding="utf-8")

    def check(self, source):
        return java_errors({Path("MainActivity.java"): source})

    def test_existing_callsites(self):
        self.assertEqual([], self.check(self.source + "\n// ACTION_CALL is not allowed."))

    def test_dialer_default_package_required(self):
        self.assertTrue(any("default Phone package" in err for err in
                            self.check(self.source.replace(".setPackage(dialer)", ""))))

    def test_local_picker_required(self):
        changed = self.source.replace("Intent.EXTRA_LOCAL_ONLY,true", "Intent.EXTRA_LOCAL_ONLY,false")
        self.assertIn("QR import must ask the Android picker for local images", self.check(changed))

    def test_kotlin_sources_are_checked(self):
        with tempfile.TemporaryDirectory() as root:
            kotlin = Path(root) / "kotlin" / "dev" / "Pay.kt"
            kotlin.parent.mkdir(parents=True)
            kotlin.write_text('val i = Intent(Intent.ACTION_CALL) // "*99#"\n', encoding="utf-8")
            (Path(root) / "java").mkdir()
            (Path(root) / "java" / "MainActivity.java").write_text(self.source, encoding="utf-8")
            found = app_sources(Path(root))
            self.assertEqual({"Pay.kt", "MainActivity.java"}, {p.name for p in found})
            self.assertTrue(any("direct calls" in err for err in java_errors(found)))

    def test_second_dial_site_in_kotlin_is_rejected(self):
        errors = java_errors({Path("MainActivity.java"): self.source,
                              Path("Handoff.kt"): "startActivity(Intent(Intent.ACTION_DIAL))"})
        self.assertIn("expected one Android dialer handoff site", errors)


class ApkTests(unittest.TestCase):
    @patch("check_contract.subprocess.run")
    @patch("check_contract.subprocess.check_output")
    def test_packaged_contract_and_required_notices(self, dump, verify):
        dump.return_value = ("package: dev.g4stein.swadeshpay\n"
                             "uses-permission: name='android.permission.CAMERA'\n")
        with tempfile.TemporaryDirectory() as root:
            apk = Path(root) / "demo.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                for name in ("ZXing-LICENSE.txt", "ZXing-NOTICE.txt"):
                    archive.writestr("assets/third-party/" + name, "test")
            self.assertEqual([], apk_errors(apk, "aapt", "apksigner"))
            verify.assert_called_once_with(["apksigner", "verify", str(apk)], check=True)
            dump.return_value += "uses-permission-sdk-23: name='android.permission.INTERNET'\n"
            self.assertTrue(any("permission boundary" in msg for msg in
                                apk_errors(apk, "aapt", "apksigner")))


if __name__ == "__main__":
    unittest.main()
