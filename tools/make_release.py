"""Builds a release for internet updates.

Usage (from this folder):
    python tools/make_release.py

1. Builds the app with build.ps1.
2. Checks its version and that it is signed with the key every frame expects.
3. Writes release/flight-frame.apk and release/manifest.json, and prints how to publish them.

Frames read https://github.com/OWNER/REPO/releases/latest/download/manifest.json (MANIFEST in Updates.java) and
install the app when its version is newer than theirs. Raise versionName in AndroidManifest.xml before each release.
"""

import json
import os
import pathlib
import re
import shutil
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
# SHA-256 of the certificate the first version was signed with. Not a secret; the key itself is in debug.keystore.
SIGNED_BY = "d517e9916c728c93a7edde267d67e54b25661e7b7e233ad10c8312fcb06d4074"


def main() -> int:
    if len(sys.argv) != 1:
        print(__doc__)
        return 1
    manifest = (ROOT / "AndroidManifest.xml").read_text(encoding="utf-8")
    version = re.search(r'versionName="([0-9]+\.[0-9]+\.[0-9]+)"', manifest)
    if not version:
        print("versionName in AndroidManifest.xml must look like 1.2.3")
        return 1
    version = version.group(1)
    if 'versionCode="1"' not in manifest:
        print("versionCode must stay 1, or frames cannot go back from a bad version. See Updates.java.")
        return 1
    if not (ROOT / "debug.keystore").exists():
        print("debug.keystore is missing. Restore it from your backup: frames refuse a version signed with a new key.")
        return 1
    java = (ROOT / "src/com/flightframe/Updates.java").read_text(encoding="utf-8")
    repo = re.search(r'"https://github\.com/([^/"]+/[^/"]+)/releases/latest/download/manifest\.json"', java)
    if not repo:
        print("MANIFEST in Updates.java does not point at a GitHub repository")
        return 1
    repo = repo.group(1)

    subprocess.run(["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(ROOT / "build.ps1")], cwd=ROOT, check=True)

    apk = ROOT / "build" / "flight-frame.apk"
    sdk = pathlib.Path(os.environ.get("ANDROID_HOME") or pathlib.Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk") / "build-tools" / "35.0.0"
    badging = subprocess.run([str(sdk / "aapt2.exe"), "dump", "badging", str(apk)], capture_output=True, encoding="utf-8", check=True).stdout
    if f"name='com.flightframe' versionCode='1' versionName='{version}'" not in badging:
        print("The build is not version", version)
        return 1
    certs = subprocess.run([str(sdk / "apksigner.bat"), "verify", "--print-certs", str(apk)], capture_output=True, encoding="utf-8", check=True).stdout
    if SIGNED_BY not in certs:
        print("Signed with a different key than the frames have. They would refuse this version.")
        return 1

    out = ROOT / "release"
    out.mkdir(exist_ok=True)
    shutil.copyfile(apk, out / "flight-frame.apk")
    tag = f"v{version}"
    (out / "manifest.json").write_text(json.dumps({
        "version": version,
        "url": f"https://github.com/{repo}/releases/download/{tag}/flight-frame.apk",
    }, indent=2) + "\n", encoding="utf-8")

    print()
    print(f"Release {tag} is ready in {out}")
    print("Publish it with the GitHub CLI:")
    print(f"  gh release create {tag} release/flight-frame.apk release/manifest.json --repo {repo} --title {tag} --notes \"What changed\"")
    return 0


if __name__ == "__main__":
    sys.exit(main())
