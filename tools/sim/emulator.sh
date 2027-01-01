#!/bin/bash
# A real Android 6.0 on a computer, with the frame's screen and memory. What it is for, and what it can't show: docs/testing.md.
# Needs bash, curl, unzip, and about 4 GB in /tmp/flightframe-emulator (or $EMU). Without /dev/kvm it works too, slower: about 2 minutes to start.
#
#   emulator.sh start              gets it the first time, starts it, waits until it is up
#   emulator.sh app [LAT,LON,Name] installs build/emulator.apk (tools/build.sh emulator) and opens it with this home (Denver)
#   emulator.sh shot OUT.png       what is on the screen
#   emulator.sh tap X Y            touches the screen, 1280 x 800
#   emulator.sh busy [SECONDS]     moves the map about (60)
#   emulator.sh memory             megabytes the app takes, and crashes and long pauses so far
#   emulator.sh adb ...            any adb command, always to this emulator and never to a frame that is plugged in
#   emulator.sh stop
set -e
R=$(cd "$(dirname "$0")/../.." && pwd); E=${EMU:-/tmp/flightframe-emulator}; S=$E/sdk; PORT=5580; P=com.flightframe
export ANDROID_SDK_ROOT=$S ANDROID_HOME=$S ANDROID_AVD_HOME=$E/avd ANDROID_I_WANT_MY_TCG=yes
adb() { "$S/platform-tools/adb" -s emulator-$PORT "$@"; }

get() { # checksum, path
  local f; f=$E/$(basename "$2"); echo "$1  $f" | sha256sum -c --status 2>/dev/null || { curl -sfL -o "$f" "https://dl.google.com/android/repository/$2"; echo "$1  $f" | sha256sum -c --quiet; }
  unzip -qo "$f" -d "$3"; rm "$f"; }

setup() {
  [ -f "$E/ready" ] && return; echo "getting the emulator, 600 MB"; mkdir -p "$S/system-images/android-23/default" "$S/platforms" "$E/avd/frame.avd"
  get a4405349d8a9c52136ab7861e5331dc40e85574bd91cb8889a298a2ff4c52e26 emulator-linux_x64-16970787.zip "$S"
  get dc3b78d8707b2163a510bc6a4715315e7735df71282d5112544fceeb96ad9ec8 platform-tools_r37.0.4-linux.zip "$S"
  get 1cc857844bdd9c57b9f2f33581835cc129c1d1439300be86d2d2d4bea9c5cb41 sys-img/android/x86-23_r10.zip "$S/system-images/android-23/default"
  printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-23\n' "$E/avd/frame.avd" > "$E/avd/frame.ini"
  printf '%s\n' abi.type=x86 hw.cpu.arch=x86 hw.cpu.ncore=2 hw.ramSize=1024 hw.lcd.width=1280 hw.lcd.height=800 hw.lcd.density=160 hw.gpu.enabled=yes hw.gpu.mode=swiftshader_indirect \
    image.sysdir.1=system-images/android-23/default/x86/ tag.id=default disk.dataPartition.size=1G > "$E/avd/frame.avd/config.ini"
  touch "$E/ready"; }

case $1 in
  start) setup; if adb get-state > /dev/null 2>&1; then echo "already running"; exit; fi
    fast=off; [ -w /dev/kvm ] && fast=on
    nohup "$S/emulator/emulator" -avd frame -port $PORT -no-window -no-audio -no-boot-anim -no-snapshot -accel $fast -gpu swiftshader_indirect > "$E/emulator.txt" 2>&1 &
    for i in $(seq 120); do [ "$(adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && { echo "ready"; exit; }; sleep 5; done; echo "it didn't start: $E/emulator.txt"; exit 1;;
  app) [ -f "$R/build/emulator.apk" ] || { echo "first: bash tools/build.sh emulator"; exit 1; }
    # Android 6 says "Failure" but ends well. An app with another throwaway key has to go first.
    out=$(adb install -r "$R/build/emulator.apk" 2>&1) || true
    if ! grep -q ^Success <<< "$out"; then adb uninstall $P > /dev/null 2>&1 || true; out=$(adb install "$R/build/emulator.apk" 2>&1) || true; fi
    grep -q ^Success <<< "$out" || { echo "$out"; exit 1; }
    adb shell am force-stop $P; adb logcat -c; adb shell "am start -n $P/.MainActivity --es home '${2:-39.74,-104.99,Denver}'" | tail -1;;
  shot) adb exec-out screencap -p > "$2";;
  tap) adb shell input tap "$2" "$3";;
  busy) end=$((SECONDS + ${2:-60})); while [ $SECONDS -lt $end ]; do adb shell input swipe 900 400 400 500 400; adb shell input swipe 500 600 700 200 400; adb shell input swipe 400 300 900 400 400; done;;
  memory) adb shell dumpsys meminfo $P | tr -d '\r' | awk '/Native Heap  /{n=$3} /Dalvik Heap  /{d=$3} / TOTAL  /&&!t{t=$2} END{if (!t) {print "the app is not running"; exit 1} printf "total %d MB, java %d, native %d\n", t/1024, d/1024, n/1024}'
    adb logcat -d | grep -E "FATAL EXCEPTION|OutOfMemory|ANR in com.flightframe|Skipped [0-9]+ frames" | tail -5;;
  adb) shift; adb "$@";;
  stop) adb emu kill;;
  *) sed -n 5,13p "$0";;
esac
