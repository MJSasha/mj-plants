#!/usr/bin/env python3
"""Verify the signed APK and generate MJ Base's stable update manifest."""
import hashlib
import json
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
verify = sys.argv[1:] == ["--verify"]
file = out / "MJPlants.apk"
if verify:
    apk = file
package = "dev.mjplants"
certificate = "7a9f47614563135d0713ea99bed0eb4d967d5e4d2e24b12e07b779a1dcc6ab80"
version = dict(line.split("=", 1) for line in (root / "version.properties").read_text().splitlines()
               if "=" in line and not line.startswith("#"))
name, code = version["versionName"], version["versionCode"]
tag = "v" + name
if os.getenv("GITHUB_REF_TYPE") == "tag" and os.getenv("GITHUB_REF_NAME") != tag:
    raise SystemExit("Release tag and version.properties disagree")
report = subprocess.check_output([build / "apksigner", "verify", "--print-certs", apk], text=True)
signers = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)", report)
test_only = (os.getenv("GITHUB_EVENT_NAME") == "workflow_dispatch" and
             os.environ["GITHUB_REF"] != "refs/heads/main")
if test_only:
    if len(signers) != 1 or certificate in signers:
        raise SystemExit("Expected a disposable key for the branch dry run")
elif signers != [certificate]:
    raise SystemExit("Unexpected signing certificate")
metadata = subprocess.check_output([build / "aapt", "dump", "badging", apk], text=True)
values = dict(re.findall(r"(\w+)='([^']*)'", metadata.splitlines()[0]))
if (values.get("name"), values.get("versionName"), values.get("versionCode")) != (package, name, code):
    raise SystemExit("The APK does not match version.properties or the application ID")
if not verify:
    out.mkdir(exist_ok=True, parents=True)
    shutil.copyfile(apk, file)
    subprocess.run([sys.executable, root / "vendor/mj-base/scripts/build-update-manifest.py",
                    "--repository", "MJSasha/mj-plants", "--tag", tag, "--apk", file,
                    "--application-id", package, "--version-name", name, "--version-code", code], check=True)
    notes = (root / "CHANGELOG.md").read_text().split(f"## {name}\n", 1)[1].split("\n## ", 1)[0].strip()
    if not notes:
        raise SystemExit("Missing release notes")
    (out / "NOTES.md").write_text(notes + "\n\nСкачайте **MJPlants.apk** или откройте **Настройки → Обновления**.\n")

checksum = hashlib.sha256(file.read_bytes()).hexdigest()
manifest = json.loads((out / "update.json").read_text())
release = "https://github.com/MJSasha/mj-plants/releases"
if manifest != {
    "schemaVersion": 1, "channel": "stable", "versionName": name, "versionCode": int(code),
    "releaseUrl": f"{release}/tag/{tag}",
    "packages": {"mobile": {"packageName": package, "url": f"{release}/download/{tag}/{file.name}",
                            "sha256": checksum, "size": file.stat().st_size}},
}:
    raise SystemExit("Unexpected update manifest")
if (out / "SHA256SUMS.txt").read_text().strip() != f"{checksum}  {file.name}":
    raise SystemExit("Unexpected APK checksum")
if not (out / "NOTES.md").read_text().strip():
    raise SystemExit("Missing release notes")
print(f"Verified {package} v{name} ({code}), manifest and {'test' if test_only else 'release'} certificate")
