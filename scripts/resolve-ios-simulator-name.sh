#!/usr/bin/env bash
set -euo pipefail
python3 <<'PY'
import json, subprocess, sys
out = subprocess.check_output(["xcrun", "simctl", "list", "devices", "available", "-j"], text=True)
data = json.loads(out)
preferred = ("iPhone 17", "iPhone 16e", "iPhone 16", "iPhone 15", "iPhone 14")
for name in preferred:
    for runtime, devices in data.get("devices", {}).items():
        if "iOS" not in runtime:
            continue
        for device in devices:
            if device.get("isAvailable") and device.get("name") == name:
                print(name)
                sys.exit(0)
for runtime, devices in data.get("devices", {}).items():
    if "iOS" not in runtime:
        continue
    for device in devices:
        if device.get("isAvailable") and "iPhone" in device.get("name", ""):
            print(device["name"])
            sys.exit(0)
sys.exit("No available iPhone simulator found")
PY
