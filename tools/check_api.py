"""Checks that the app only calls Android features that exist on the oldest version it supports (minSdkVersion).

The compiler can't tell: it builds against a new Android, and a call that is too new only fails on the old frame.
Usage: python tools/check_api.py   (after build.ps1)
"""
import os, re, subprocess, sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SDK = Path(os.environ.get("ANDROID_HOME") or Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk")
MIN = int(re.search(r'minSdkVersion="(\d+)"', (ROOT / "AndroidManifest.xml").read_text()).group(1))

classes = {}
for c in ET.parse(SDK / "platforms" / "android-35" / "data" / "api-versions.xml").getroot().iter("class"):
    since = int(str(c.get("since", "1")).split(".")[0])
    classes[c.get("name")] = (since, [e.get("name") for e in c if e.tag in ("extends", "implements")],
        {e.get("name"): int(str(e.get("since", since)).split(".")[0]) for e in c if e.tag in ("method", "field")})

def since(cls, member):
    if cls not in classes:
        return None
    s, parents, members = classes[cls]
    found = [max(s, members[member])] if member in members else []
    found += [x for x in (since(p, member) for p in parents) if x is not None]
    return min(found) if found else None

files = [str(p) for p in (ROOT / "build" / "classes").rglob("*.class")]
out = subprocess.run(["javap", "-c", "-p", "-cp", str(ROOT / "build" / "classes")] + files, capture_output=True, text=True).stdout
# Always there, but inherited from a class that Android's list leaves out.
KNOWN = {("java/lang/StringBuilder", "setCharAt"), ("java/lang/StringBuilder", "setLength")}
bad, checked = set(), 0
for m in re.finditer(r"// (?:Interface)?(Method|Field) ([\w/$]+)\.\"?([\w$<>]+)\"?:(\S+)", out):
    kind, cls, name, sig = m.groups()
    if cls not in classes or (cls, name) in KNOWN:
        continue
    checked += 1
    level = since(cls, name + sig if kind == "Method" else name)
    if level is None or level > MIN:
        bad.add(f"{cls}.{name}{sig if kind == 'Method' else ''}: Android API {level}")
print(f"{checked} calls checked against API {MIN}")
print("\n".join(sorted(bad)) or "all exist")
sys.exit(1 if bad or not checked else 0)
