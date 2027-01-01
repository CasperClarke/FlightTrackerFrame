#!/bin/bash
# The app's behavior on a simulated Android 6 (Robolectric), on a computer. Why and when: docs/testing.md.
# Needs what tools/look/look.sh needs: bash (on Windows in WSL), Java 17 or newer, Python 3, curl and unzip, and about 1 GB the first time.
#
#   sim.sh build                compile the app and the tests. After every change.
#   sim.sh release              the short set for every release, about 2 minutes
#   sim.sh                      all of them, $JOBS at a time (2). Each takes up to 2 GB of memory.
#   sim.sh StayTest             those of one class
#   sim.sh StayTest port        one
#
# Each prints PASSED, FAILED or STOPPED and where its log is. In a log, lines with WRONG say what was seen and what was expected.
set -e
K=$(cd "$(dirname "$0")" && pwd); R=$(cd "$K/../.." && pwd); L=${LOOK:-/tmp/flightframe-look}; O=${SIM:-/tmp/flightframe-sim}
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
# Before every release. The rest only when its part of the app changed: docs/testing.md.
RELEASE="TapTest:shipsOn TapTest:shipsOff TapTest:upright StayTest:plane StayTest:ships StayTest:takeoff KeepTest:planes StepTest:crowd StepTest:way StepTest:follow CardTest:picture
  TourTest:ships TourTest:usual TourTest:nextButton TourTest:stayButton RecallTest:openIt"

path() { echo "$(ls "$L"/libs/*.jar | paste -sd:):$R/libs/conscrypt-2.10.0.jar:$(ls "$L"/platform-35_r02/*/android.jar)"; }
compile() { local with=$1 to=$2; shift 2; javac -nowarn -Xlint:-options -encoding UTF-8 -cp "$with" -d "$to" "$@" 2> "$O/javac.txt" || { grep -A3 error: "$O/javac.txt"; exit 1; }; }

build() {
  bash "$R/tools/look/look.sh" setup
  rm -rf "$O"; mkdir -p "$O"/{app,tests,logs,cfg/com/android/tools,cfg/com/flightframe}
  local jar a; jar=$(ls "$L"/platform-35_r02/*/android.jar); a=$(ls "$L"/build-tools_r35_linux/*/aapt2)
  "$a" compile --dir "$R/res" -o "$O/res.zip"
  "$a" link -o "$O/app.apk" -I "$jar" --manifest "$R/AndroidManifest.xml" -A "$R/assets" "$O/res.zip"
  printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=com.flightframe\n' "$O/app.apk" "$R/AndroidManifest.xml" "$R/assets" > "$O/cfg/com/android/tools/test_config.properties"
  # Without QuietCanvas the simulator writes down every step of every drawing, and gets slower and slower.
  echo 'shadows=com.flightframe.QuietCanvas,com.flightframe.GlShadow,com.flightframe.GlShadow$Utils,com.flightframe.GlShadow$Surface' | tee "$O/cfg/robolectric.properties" > "$O/cfg/com/flightframe/robolectric.properties"
  compile "$jar:$R/libs/conscrypt-2.10.0.jar" "$O/app" --release 8 $(find "$R/src" -path '*com/flightframe*' -name '*.java')
  compile "$O/app:$(path)" "$O/tests" "$K"/*.java
  touch "$O/ready"; echo "built"; }

one() { # Class method. The proxy that isn't there keeps the tests off the network.
  local log=$O/logs/$1-$2.txt t=$SECONDS
  timeout "${LIMIT:-900}" java -Xmx2g -Dgl="${GL:-fake}" -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=1 -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=1 \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$L/android" --add-opens java.base/java.net=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED \
    -cp "$O/tests:$O/cfg:$O/app:$(path)" One "com.flightframe.$1" "$2" > "$log" 2>&1 || true
  echo "$(grep -oE '^(PASSED|FAILED)$' "$log" || echo STOPPED) $1 $2, $((SECONDS - t)) s, $log"; grep -m 5 '^WRONG' "$log" || true; }

tests() { for f in "$K"/${1:-*}Test.java; do c=$(basename "$f" .java); grep -oE '@Test[^{;]*void [A-Za-z0-9]+' "$f" | sed "s/.* /$c:/"; done; }

case $1 in
  build) build; exit;;
  --one) one "$2" "$3"; exit;;
  -h|--help) sed -n 2,12p "$0"; exit;;
esac
[ -f "$O/ready" ] || build
if [ -n "$2" ]; then one "$1" "$2"; exit; fi
{ if [ "$1" = release ]; then printf '%s\n' $RELEASE; else tests "${1%Test}"; fi; } | tr ':' ' ' | xargs -P "${JOBS:-2}" -L 1 bash "$K/sim.sh" --one | tee "$O/all.txt"
echo "$(grep -c ^PASSED "$O/all.txt" || true) passed, $(grep -cE '^(FAILED|STOPPED)' "$O/all.txt" || true) not"
! grep -qE '^(FAILED|STOPPED)' "$O/all.txt"
