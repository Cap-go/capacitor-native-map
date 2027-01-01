#!/usr/bin/env bash
# Prints the UDID of an available iPhone simulator on the newest installed iOS runtime,
# so `xcodebuild -destination id=<udid>` never pairs a device name with the wrong runtime.
# Usage: resolve-ios-simulator-id.sh [path-to-simctl-json]  (the argument is for tests)
set -euo pipefail
python3 - "$@" <<'PY'
import json, re, subprocess, sys

if len(sys.argv) > 1:
    with open(sys.argv[1]) as fh:
        data = json.load(fh)
else:
    data = json.loads(subprocess.check_output(["xcrun", "simctl", "list", "devices", "available", "-j"], text=True))

def runtime_version(runtime):
    match = re.search(r"iOS-(\d+(?:-\d+)*)$", runtime)
    return tuple(int(p) for p in match.group(1).split("-")) if match else None

preferred = ("iPhone 17", "iPhone 16e", "iPhone 16", "iPhone 15", "iPhone 14")
runtimes = sorted(
    ((v, r) for r in data.get("devices", {}) if (v := runtime_version(r)) is not None),
    reverse=True,
)
for _, runtime in runtimes:
    devices = [d for d in data["devices"][runtime] if d.get("isAvailable", True) and "iPhone" in d.get("name", "")]
    if not devices:
        continue
    for name in preferred:
        for device in devices:
            if device["name"] == name:
                print(device["udid"])
                sys.exit(0)
    print(devices[0]["udid"])
    sys.exit(0)
sys.exit("No available iPhone simulator found")
PY
