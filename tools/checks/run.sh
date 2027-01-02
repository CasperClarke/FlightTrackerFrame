#!/bin/bash
# Compiles and runs all checks of this folder on Linux (or in WSL), after tools/build.sh. Or only those named: run.sh TrainChecks TourChecks
set -e
K=$(cd "$(dirname "$0")" && pwd); R=$(cd "$K/../.." && pwd); L=${LOOK:-/tmp/flightframe-look}; O=$R/build/checks; J=$L/json-20240303.jar
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
SUM=3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed
[ -d "$R/build/classes" ] || { echo "first: bash tools/build.sh"; exit 1; }
for m in https://maven-central.storage-download.googleapis.com/maven2 https://repo1.maven.org/maven2; do echo "$SUM  $J" | sha256sum -c --status 2>/dev/null && break; curl -sfL -m 60 -o "$J" "$m/org/json/json/20240303/json-20240303.jar" || true; done
echo "$SUM  $J" | sha256sum -c --quiet
A=${ANDROID_HOME:-$L/sdk}/platforms/android-35/android.jar; [ -f "$A" ] || A=$(ls "$L"/platform-35_r02/*/android.jar)
mkdir -p "$O"; javac -nowarn -encoding UTF-8 -cp "$R/build/classes:$A" -d "$O" "$K"/*.java "$K"/android/util/*.java
cd "$R"; bad=0
for c in ${@:-$(cd "$K" && ls *Checks.java | sed 's/.java//')}; do
  a=; [ $c = PlansChecks ] && a=assets/zones.bin
  if out=$(java -cp "$J:$O:$R/build/classes:$A" "com.flightframe.$c" $a 2>&1); then echo "ok    $c: $(tail -1 <<< "$out")"; else bad=1; echo "WRONG $c"; tail -15 <<< "$out"; fi; done
exit $bad
