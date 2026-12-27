#!/usr/bin/env python3
"""Verify the signed APK and generate MJ Base's stable update manifest."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
sdk = Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
build = sdk / "build-tools/35.0.0"
apk = root / "app/build/outputs/apk/release/app-release.apk"
out = root / "dist/release"
package = "dev.mjplants"
certificate = "7a9f47614563135d0713ea99bed0eb4d967d5e4d2e24b12e07b779a1dcc6ab80"
version = dict(line.split("=", 1) for line in (root / "version.properties").read_text().splitlines()
               if "=" in line and not line.startswith("#"))
name, code = version["versionName"], version["versionCode"]
tag = "v" + name
if os.getenv("GITHUB_REF_TYPE") == "tag" and os.getenv("GITHUB_REF_NAME") != tag:
    raise SystemExit("Release tag and version.properties disagree")
report = subprocess.check_output([build / "apksigner", "verify", "--print-certs", apk], text=True)
if re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)", report) != [certificate]:
    raise SystemExit("Unexpected signing certificate")
metadata = subprocess.check_output([build / "aapt", "dump", "badging", apk], text=True)
values = dict(re.findall(r"(\w+)='([^']*)'", metadata.splitlines()[0]))
if (values.get("name"), values.get("versionName"), values.get("versionCode")) != (package, name, code):
    raise SystemExit("The APK does not match version.properties or the application ID")
out.mkdir(exist_ok=True, parents=True)
file = out / "MJPlants.apk"
shutil.copyfile(apk, file)
subprocess.run([sys.executable, root / "vendor/mj-base/scripts/build-update-manifest.py",
                "--repository", "MJSasha/mj-plants", "--tag", tag, "--apk", file,
                "--application-id", package, "--version-name", name, "--version-code", code], check=True)
print(f"Verified {package} {tag} ({code}) and the release certificate")
