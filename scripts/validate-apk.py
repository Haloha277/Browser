#!/usr/bin/env python3
"""Validate the final IFIE debug APK produced by Gradle."""
from pathlib import Path
import sys
import zipfile

apk = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("build-outputs/app-debug.apk")
print(f"IFIE APK validation target: {apk}")
if not apk.is_file():
    print("IFIE APK VALIDATION FAILED: file does not exist")
    raise SystemExit(1)
size = apk.stat().st_size
print(f"IFIE APK SIZE: {size} bytes")
if size <= 0:
    print("IFIE APK VALIDATION FAILED: file is empty")
    raise SystemExit(1)
if not zipfile.is_zipfile(apk):
    print("IFIE APK VALIDATION FAILED: binary is not a valid APK archive")
    raise SystemExit(1)
try:
    with zipfile.ZipFile(apk) as archive:
        names = set(archive.namelist())
        missing = sorted({"AndroidManifest.xml", "classes.dex"} - names)
        if missing:
            print("IFIE APK VALIDATION FAILED: missing entries: " + ", ".join(missing))
            raise SystemExit(1)
        corrupt = archive.testzip()
        if corrupt is not None:
            print(f"IFIE APK VALIDATION FAILED: corrupt entry {corrupt}")
            raise SystemExit(1)
except (OSError, zipfile.BadZipFile) as error:
    print(f"IFIE APK VALIDATION FAILED: {error}")
    raise SystemExit(1)
print("IFIE APK VALIDATION SUCCESS")
