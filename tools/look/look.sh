#!/bin/bash
# Draws anything in the livery file with the app's own code, on a computer, and checks that frames will take the file.
# Needs bash, Java 17 or newer, Python 3, curl and unzip; about 900 MB in /tmp/flightframe-look (or $LOOK) the first time.
#
#   look.sh setup                                   only get the simulator and the build tools. Changes nothing here.
#   look.sh build                                   make_liveries.py, then compile the app. After every change.
#   look.sh plane OUT.png b738:SWA g280:N565AB      side views, wheels and lights on; shape:paint, more after another colon: a tail number
#   look.sh above OUT.png B738:SWA C172:CESS        from above; type code:paint
#   look.sh rocket OUT.png "Vulcan VC4S" "*Falcon 9"        on the pad, by the launch list's names; * in front: with a crew
#   look.sh liftoff OUT.png "Vulcan VC4S"           the seconds around liftoff
#   look.sh landing OUT.png "Falcon 9" "Landing Zone 4" ship tower      the rocket, then where it comes down
#   look.sh craft OUT.png "Crew Dragon up" 25544 sleigh     any drawing of spacecraft.py, rocketart.py or places.py, large
#   look.sh ship OUT.png "Icon of the Seas"         from the side and from above
#   look.sh train OUT.png "m alc42 vsleep"          a landscape (a letter of landscapes.py) and the vehicles before it, then from above
#   look.sh metro OUT.png "s Red Harvard red4=1938 red4.r=1939"   what is behind a subway train (a letter of metros.py), its line and station, and its cars
#   look.sh behind OUT.png big runway night:big      what passes behind an aircraft on its card (names of airside.py)
#   look.sh port OUT.png USMIA "USMIA=Icon of the Seas" night:USMIA     a port alone, with a ship at its quay, at night
#   look.sh scene OUT.png gatun "hubbard,snow=Zuiderdam@8" sea,night,thunder    a ship at a place of ship_scenes.py, in weather, a second of it
#   look.sh scene OUT.png NLRTM USMIA,night NOSVG,tied      a ship close to a port, at its quay (tied) or at anchor (off)
#   look.sh ways OUT.txt                           sails into and out of every berth; for tools/ports/hullway.py. No line may say WRONG.
#   look.sh check                                   everything that has to be all right before publishing. No line may say WRONG.
set -e
K=$(cd "$(dirname "$0")" && pwd); R=$(cd "$K/../.." && pwd); O=${LOOK:-/tmp/flightframe-look}
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=

get() { # checksum, path, folder. Google's copy comes first: Maven Central often turns cloud computers away.
  local f; f=$3/$(basename "$2"); [ -f "$f" ] && echo "$1  $f" | sha256sum -c --status && return
  for m in https://maven-central.storage-download.googleapis.com/maven2 https://maven.google.com https://repo1.maven.org/maven2; do
    curl -sfL -m 300 -o "$f" "$m/$2" && echo "$1  $f" | sha256sum -c --status && return; done
  echo "could not get $2"; return 1; }

sdk() { # name, checksum
  curl -sfL -o "$O/$1.zip" "https://dl.google.com/android/repository/$1.zip"; echo "$2  $O/$1.zip" | sha256sum -c --status; mkdir -p "$O/$1"; unzip -qo "$O/$1.zip" -d "$O/$1"; }

setup() {
  [ "$O/ready" -nt "$K/jars.txt" ] && return; echo "getting the Android simulator, some minutes"; mkdir -p "$O/libs" "$O/android"
  while read -r s p; do case $p in */android-all-*) get "$s" "$p" "$O/android";; *) get "$s" "$p" "$O/libs";; esac; done < "$K/jars.txt"
  for a in "$O"/libs/*.aar; do unzip -qoj "$a" classes.jar -d "$O"; mv "$O/classes.jar" "${a%.aar}-aar.jar"; done
  sdk platform-35_r02 0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0
  sdk build-tools_r35_linux bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88
  python3 -c "import fontTools" 2>/dev/null || python3 -m pip -q install fonttools || { echo "Python needs fonttools: python3 -m pip install fonttools"; exit 1; }
  touch "$O/ready"; }

android() { ls "$O"/platform-35_r02/*/android.jar; }
path() { echo "$(ls "$O"/libs/*.jar | paste -sd:):$R/libs/conscrypt-2.10.0.jar:$(android)"; }

java_() { # classes to compile against, where to, files
  local with=$1 to=$2; shift 2; mkdir -p "$to"
  javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp "$with" -d "$to" "$@" 2> "$O/javac.txt" || { grep -A3 error "$O/javac.txt"; exit 1; }; }

compile() { java_ "$(android):$R/libs/conscrypt-2.10.0.jar" "$2" $(find "$1" -path '*com/flightframe*' -name '*.java'); touch "$2/done"; } # an app's code, where to

build() {
  setup; (cd "$R" && python3 -B tools/make_liveries.py)
  mkdir -p "$O/cfg/com/android/tools"; local a=("$O"/build-tools_r35_linux/*/aapt2)
  "${a[0]}" compile --dir "$R/res" -o "$O/res.zip"
  "${a[0]}" link -o "$O/app.apk" -I "$(android)" --manifest "$R/AndroidManifest.xml" -A "$R/assets" "$O/res.zip"
  printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_custom_package=com.flightframe\n' "$O/app.apk" "$R/AndroidManifest.xml" > "$O/cfg/com/android/tools/test_config.properties"
  compile "$R/src" "$O/app"; }

run() { # compiled app, class, name of the run, the rest
  local app=$1 c=$2 log=$O/$2-$3.txt; shift 3
  [ "$app-tests/$c.ok" -nt "$K/$c.java" ] && [ "$app-tests/$c.ok" -nt "$app/done" ] || { java_ "$app:$(path)" "$app-tests" "$K/$c.java"; touch "$app-tests/$c.ok"; }
  timeout 400 java -Xmx1500m --add-opens java.base/java.lang=ALL-UNNAMED -Drobolectric.offline=true -Drobolectric.dependency.dir="$O/android" -Drepo="$R" "$@" \
    -cp "$app-tests:$O/cfg:$app:$(path)" org.junit.runner.JUnitCore "com.flightframe.$c" > "$log" 2>&1 || true
  sed -nE 's/^\.?say +//p; s/^\.?(WRONG)/\1/p' "$log"
  grep -qE '^(OK|\.?WRONG)' "$log" || { grep -E '(Exception|Error|Caused by)' "$log" | head -5; echo "WRONG $c stopped, all it said is in $log"; }; }

draw() { # what, picture, names
  local what=$1 out; out=$(realpath -m "$2"); shift 2; [ -f "$O/app/done" ] || build; mkdir -p "$(dirname "$out")"
  printf '%s\n' "$@" > "$O/names.txt"; run "$O/app" Look "$what" -Dwhat="$what" -Dout="$out" -Dnames="$O/names.txt"; }

check() {
  build; python3 -B "$K/shrunk.py" "$R/assets/liveries.txt" || true
  run "$O/app" Look all -Dwhat=all
  echo "this version"; run "$O/app" Takes here
  git -C "$R" fetch -q --tags origin 2>/dev/null || echo "no connection, so only with the versions that are here"
  for t in $(git -C "$R" tag | grep -E '^v[0-9.]+$' | sort -V | tail -2); do
    [ -f "$O/$t/done" ] || { mkdir -p "$O/$t-src"; git -C "$R" archive "$t" src | tar x -C "$O/$t-src"; compile "$O/$t-src" "$O/$t"; }
    echo "version $t"; run "$O/$t" Takes "$t"; done; }

case $1 in
  setup) setup;; build) build;; check) check;;
  ways) [ -n "$2" ] || { echo "a file for the ships' places"; exit 1; }; [ -f "$O/app/done" ] || build; run "$O/app" Ways ways -Dout="$(realpath -m "$2")";;
  plane|above|rocket|liftoff|landing|craft|ship|train|metro|behind|port|scene) [ $# -gt 2 ] || { echo "a picture's name, and what to draw"; exit 1; }; draw "$@";;
  *) sed -n 2,22p "$0";;
esac
