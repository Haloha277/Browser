#!/usr/bin/env python3
"""Validate IFIE's final debug APK binary."""
from pathlib import Path
import sys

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
print("IFIE APK VALIDATION SUCCESS")
