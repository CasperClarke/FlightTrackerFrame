#!/bin/bash
# The app's behavior on a simulated Android 6 (Robolectric), on a computer. Why and when: docs/testing.md.
# Needs what tools/look/look.sh needs: bash (on Windows in WSL), Java 17 or newer, Python 3, curl and unzip, and about 1 GB the first time.
#
#   sim.sh release              the short set for every release, about 2 minutes
#   sim.sh                      all of them, $JOBS at a time (as many as the computer has cores). Each takes up to 1.5 GB of memory.
#   sim.sh StayTest RecallTest  those of some classes
#   sim.sh StayTest port        one
#   sim.sh build                only compile. The others do it themselves when something changed.
#
# What passed isn't run again until the app or the test changes: after all of them, "release" has nothing left to do. AGAIN=1 runs it anyway, and so
# does naming one test. The version's number doesn't count as a change.
# Each prints PASSED, FAILED or STOPPED and where its log is. In a log, lines with WRONG say what was seen and what was expected.
set -e
K=$(cd "$(dirname "$0")" && pwd); R=$(cd "$K/../.." && pwd); L=${LOOK:-/tmp/flightframe-look}; O=${SIM:-/tmp/flightframe-sim}
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
# Before every release. The rest only when its part of the app changed: docs/testing.md.
RELEASE="TapTest:shipsOn TapTest:shipsOff TapTest:upright StayTest:plane StayTest:ships StayTest:takeoff KeepTest:planes StepTest:crowd StepTest:way StepTest:follow CardTest:picture
  TourTest:ships TourTest:usual TourTest:nextButton TourTest:stayButton RecallTest:openIt"

path() { echo "$(ls "$L"/libs/*.jar | paste -sd:):$R/libs/conscrypt-2.10.0.jar:$(ls "$L"/platform-35_r02/*/android.jar)"; }
compile() { local with=$1 to=$2; shift 2; javac -nowarn -Xlint:-options -encoding UTF-8 -cp "$with" -d "$to" "$@" 2> "$O/javac.txt" || { grep -A3 error: "$O/javac.txt"; exit 1; }; }

# What the app and the tests were made of. A test counts for itself, the rest for all.
sums() { (cd "$R"; find src res assets libs tools/sim -type f \( -path 'tools/sim/*' ! -name '*.java' ! -name sim.sh -o -print0 \) | sort -z | xargs -0 sha256sum; sed 's/android:version[A-Za-z]*="[^"]*"//g' AndroidManifest.xml | sha256sum); }
build() {
  local now; now=$(sums)
  bash "$R/tools/look/look.sh" setup
  [ ! -d "$O.passed" ] || find "$O.passed" -type f -mtime +7 -delete
  rm -rf "$O"; mkdir -p "$O"/{app,tests,logs,cfg/com/android/tools,cfg/com/flightframe}
  local jar a; jar=$(ls "$L"/platform-35_r02/*/android.jar); a=$(ls "$L"/build-tools_r35_linux/*/aapt2)
  "$a" compile --dir "$R/res" -o "$O/res.zip"
  "$a" link -o "$O/app.apk" -I "$jar" --manifest "$R/AndroidManifest.xml" -A "$R/assets" "$O/res.zip"
  printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=com.flightframe\n' "$O/app.apk" "$R/AndroidManifest.xml" "$R/assets" > "$O/cfg/com/android/tools/test_config.properties"
  # Without QuietCanvas the simulator writes down every step of every drawing, and gets slower and slower.
  echo 'shadows=com.flightframe.QuietCanvas,com.flightframe.GlShadow,com.flightframe.GlShadow$Utils,com.flightframe.GlShadow$Surface' | tee "$O/cfg/robolectric.properties" > "$O/cfg/com/flightframe/robolectric.properties"
  compile "$jar:$R/libs/conscrypt-2.10.0.jar" "$O/app" --release 8 $(find "$R/src" -path '*com/flightframe*' -name '*.java')
  compile "$O/app:$(path)" "$O/tests" "$K"/*.java
  echo "$now" > "$O/ready"; echo "built"; }
# The file that says that this test passed with exactly this.
mark() { echo "$O.passed/$( { grep -v 'Test\.java$' "$O/ready"; grep "/$1\.java$" "$O/ready"; echo "${GL:-fake}"; } | sha256sum | cut -c1-24)-$1-$2"; }

one() { # Class method. The proxy that isn't there keeps the tests off the network.
  local log=$O/logs/$1-$2.txt t=$SECONDS
  timeout "${LIMIT:-900}" java -Xmx1500m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Dgl="${GL:-fake}" -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=1 -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=1 \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$L/android" --add-opens java.base/java.net=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED \
    -cp "$O/tests:$O/cfg:$O/app:$(path)" One "com.flightframe.$1" "$2" > "$log" 2>&1 || true
  local how; how=$(grep -oE '^(PASSED|FAILED)$' "$log" || echo STOPPED); t=$((SECONDS - t))
  echo "$how $1 $2, $t s, $log"; grep -m 5 '^WRONG' "$log" || true
  mkdir -p "$O.passed"; if [ $how = PASSED ]; then echo $t > "$(mark $1 $2)"; else rm -f "$(mark $1 $2)"; fi; }

tests() { for f in "$K"/${1:-*}Test.java; do c=$(basename "$f" .java); grep -oE '@Test[^{;]*void [A-Za-z0-9]+' "$f" | sed "s/.* /$c:/"; done; }

case $1 in
  build) build; exit;;
  --one) one "$2" "$3"; exit;;
  -h|--help) sed -n 2,16p "$0"; exit;;
esac
[ "$(cat "$O/ready" 2> /dev/null)" = "$(sums)" ] || build
if [ -n "$2" ] && [[ $2 != *Test ]]; then one "$1" "$2"; exit; fi
before=0; run=()
while IFS=: read -r c m; do if [ -z "$AGAIN" ] && [ -f "$(mark $c $m)" ]; then before=$((before + 1)); else run+=("$c $m"); fi
done < <(if [ "$1" = release ]; then printf '%s\n' $RELEASE; elif [ $# = 0 ]; then tests; else for c in "$@"; do tests "${c%Test}"; done; fi | sort -u)
[ $before = 0 ] || echo "$before passed before with exactly this app and these tests, so they don't run again (AGAIN=1 does)"
: > "$O/all.txt"
# The long ones first, so that none is left over at the end.
long() { case $1 in "TourTest usual"|"TourTest refused"|"TourTest placeShip"|"StationTest elsewhere"|"TourTest night") echo 1;; Tour*|Tap*|Metro*) echo 2;; *) echo 3;; esac; }
[ ${#run[@]} = 0 ] || for t in "${run[@]}"; do echo "$(long "$t") $t"; done | sort | cut -d' ' -f2- | xargs -P "${JOBS:-$(nproc)}" -L 1 bash "$K/sim.sh" --one | tee "$O/all.txt"
echo "$(($(grep -c ^PASSED "$O/all.txt" || true) + before)) passed, $(grep -cE '^(FAILED|STOPPED)' "$O/all.txt" || true) not"
! grep -qE '^(FAILED|STOPPED)' "$O/all.txt"
