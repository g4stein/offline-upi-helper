"""Check the Android beta's public surface and no-data boundaries."""

import argparse
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
CAMERA = "android.permission.CAMERA"
MAIN = "android.intent.action.MAIN"
LAUNCHER = "android.intent.category.LAUNCHER"
PACKAGE = "dev.g4stein.swadeshpay"
APP = Path("app/src/main")
SURFACES = {"activity", "activity-alias", "service", "receiver", "provider"}


def name(element):
    return element.get(ANDROID + "name")


def manifest_errors(source, extraction):
    errors = []
    permissions = [name(child) for child in source if child.tag.startswith("uses-permission")]
    if permissions != [CAMERA]:
        errors.append("source manifest must declare CAMERA exactly once, with no other permission")
    camera_features = [feature for feature in source.findall("uses-feature")
                       if name(feature) == "android.hardware.camera.any"]
    if len(camera_features) != 1 or camera_features[0].get(ANDROID + "required") != "false":
        errors.append("camera hardware must remain optional")
    applications = source.findall("application")
    if len(applications) != 1:
        return errors + ["expected exactly one application element"]
    app = applications[0]
    for attribute, expected in {"allowBackup": "false", "fullBackupContent": "false",
                                "dataExtractionRules": "@xml/data_extraction",
                                "usesCleartextTraffic": "false"}.items():
        if app.get(ANDROID + attribute) != expected:
            errors.append(f"application {attribute} must be {expected}")
    components = [component for component in app if component.tag in SURFACES]
    expected = {"MainActivity": "true", "ScanActivity": "false"}
    actual = {}
    for component in components:
        short_name = (name(component) or "").removeprefix(PACKAGE + ".").removeprefix(".")
        if component.tag != "activity" or short_name in actual:
            errors.append(f"unexpected or duplicate Android component: {name(component)}")
        actual[short_name] = component.get(ANDROID + "exported")
        filters = component.findall("intent-filter")
        if short_name == "MainActivity":
            if (len(filters) != 1 or len(filters[0]) != 2 or
                    {(child.tag, name(child)) for child in filters[0]} != {
                        ("action", MAIN), ("category", LAUNCHER)}):
                errors.append("MainActivity must expose only MAIN/LAUNCHER")
        elif filters:
            errors.append(f"{short_name} must not have intent filters")
    if actual != expected:
        errors.append("only MainActivity may be exported; ScanActivity must be private")
    if extraction.tag != "data-extraction-rules":
        errors.append("unexpected data extraction rules root")
    for mode in ("cloud-backup", "device-transfer"):
        rules = extraction.findall(mode)
        if (len(rules) != 1 or not any(
                rule.get("domain") == "sharedpref" and rule.get("path") == "."
                for rule in rules[0].findall("exclude"))):
            errors.append(f"{mode} must exclude all shared preferences")
    return errors


def strip_java_comments(text):
    pattern = r'("(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\')|//[^\n]*|/\*[\s\S]*?\*/'
    return re.sub(pattern, lambda match: match[1] or " ", text)


def app_sources(base):
    """Java and Kotlin app sources. Kotlin shares Java's comment and string syntax for these checks."""
    found = {}
    for root in ("java", "kotlin"):
        for pattern in ("*.java", "*.kt"):
            found.update({p: p.read_text(encoding="utf-8") for p in (base / root).rglob(pattern)})
    return found


def java_errors(sources):
    """Narrow structural tripwires on Java and Kotlin sources; not whole-program data-flow analysis."""
    errors = []
    dial_sites = []
    picker_sites = []
    for file, source in sources.items():
        body = strip_java_comments(source)
        if re.search(r"\b(?:ACTION_CALL|ACTION_CALL_PRIVILEGED|placeCall|sendUssdRequest|"
                     r"NotificationListenerService|AccessibilityService|SmsManager|READ_SMS)\b", body):
            errors.append(f"{file}: direct calls, USSD automation, or privileged data services are not supported")
        for match in re.finditer(r"\bACTION_DIAL\b", body):
            dial_sites.append((file, body, match.start()))
        for match in re.finditer(r"\bACTION_OPEN_DOCUMENT\b", body):
            picker_sites.append((file, body, match.start()))
    if len(dial_sites) != 1:
        errors.append("expected one Android dialer handoff site")
    else:
        file, body, offset = dial_sites[0]
        if (file.name != "MainActivity.java"
                or not re.search(r'\bDIAL_CODE\s*=\s*"\*99#"', body)
                or not re.search(r'\bdialer\s*=\s*[^;]*getDefaultDialerPackage\(\)', body)
                or not re.match(r'ACTION_DIAL\s*,\s*Uri\.fromParts\(\s*"tel"\s*,\s*DIAL_CODE\s*,\s*null\s*\)\s*\)\s*\.setPackage\(\s*dialer\s*\)',
                                body[offset:])):
            errors.append("dialer intent must send the fixed *99# code to the default Phone package")
    if len(picker_sites) != 1:
        errors.append("expected one Android document picker site")
    else:
        file, body, offset = picker_sites[0]
        invocation = body[offset:].split(";", maxsplit=1)[0]
        if (file.name != "MainActivity.java"
                or not re.search(r'\.setType\(\s*"image/\*"\s*\)', invocation)
                or not re.search(r'\.putExtra\(\s*Intent\.EXTRA_LOCAL_ONLY\s*,\s*true\s*\)', invocation)):
            errors.append("QR import must ask the Android picker for local images")
    return errors


def apk_errors(apk, aapt, apksigner):
    errors = []
    subprocess.run([apksigner, "verify", str(apk)], check=True)
    output = subprocess.check_output([aapt, "dump", "permissions", str(apk)], text=True)
    if not re.search(rf"^package:\s*{re.escape(PACKAGE)}\s*$", output, re.M):
        errors.append("packaged APK has an unexpected package ID")
    permissions = re.findall(r"^uses-permission(?:-[\w-]+)?:\s+name='([^']+)'",
                             output, re.M)
    if permissions != [CAMERA]:
        errors.append(f"packaged APK permission boundary changed: {permissions}")
    with zipfile.ZipFile(apk) as archive:
        for file in ("ZXing-LICENSE.txt", "ZXing-NOTICE.txt"):
            if f"assets/third-party/{file}" not in archive.namelist():
                errors.append(f"packaged APK is missing {file}")
    return errors


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    cli.add_argument("--apk", type=Path)
    cli.add_argument("--build-tools", type=Path)
    args = cli.parse_args()
    if bool(args.apk) != bool(args.build_tools):
        cli.error("--apk and --build-tools must be provided together")
    try:
        base = args.root / APP
        errors = manifest_errors(ET.parse(base / "AndroidManifest.xml").getroot(),
                                 ET.parse(base / "res/xml/data_extraction.xml").getroot())
        errors.extend(java_errors(app_sources(base)))
        if args.apk:
            errors.extend(apk_errors(args.apk, str(args.build_tools / "aapt"),
                                     str(args.build_tools / "apksigner")))
    except (OSError, ET.ParseError, subprocess.CalledProcessError, zipfile.BadZipFile) as error:
        print(f"Android contract check failed: {error}", file=sys.stderr)
        return 1
    for error in errors:
        print(f"Android contract: {error}", file=sys.stderr)
    if not errors:
        print("Android contract verified" + (" (source and APK)" if args.apk else " (source)"))
    return int(bool(errors))


if __name__ == "__main__":
    sys.exit(main())
