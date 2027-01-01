#!/bin/bash
# Builds the app on Linux (or in WSL) with the same steps as build.ps1. Needs bash, Java 17 or newer, curl, zip and unzip.
# Takes the SDK from $ANDROID_HOME, or gets the parts it needs itself (tools/look/look.sh setup).
#
#   tools/build.sh                     build/flight-frame.apk, for a frame
#   tools/build.sh emulator            build/emulator.apk, which also runs on the x86 emulator (tools/sim/emulator.sh)
#   tools/build.sh emulator pretend    the same, but it asks tools/sim/traffic.py on this computer for everything instead of the internet
#
# Signed with debug.keystore if it is here, else with a throwaway key. Frames refuse an update that has the throwaway key.
set -e
R=$(cd "$(dirname "$0")/.." && pwd); L=${LOOK:-/tmp/flightframe-look}; B=$R/build; SRC=$R/src; C=$R/libs/conscrypt-2.10.0.jar
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
if [ ! -d "$ANDROID_HOME/build-tools/35.0.0" ] || [ ! -d "$ANDROID_HOME/platforms/android-35" ]; then
  bash "$R/tools/look/look.sh" setup; ANDROID_HOME=$L/sdk; mkdir -p "$L"/sdk/{build-tools,platforms}
  ln -sfn "$(ls -d "$L"/build-tools_r35_linux/*/)" "$L/sdk/build-tools/35.0.0"; ln -sfn "$(ls -d "$L"/platform-35_r02/*/)" "$L/sdk/platforms/android-35"
fi
T=$ANDROID_HOME/build-tools/35.0.0; J=$ANDROID_HOME/platforms/android-35/android.jar

rm -rf "$B"; mkdir -p "$B"/{res,classes,dex,pack}
if [ "$2" = pretend ]; then
  cp -r "$R/src" "$B/src"; SRC=$B/src
  sed -i 's|(HttpURLConnection) new URL(url).openConnection()|(HttpURLConnection) new URL(url.replaceFirst("https://", "http://10.0.2.2:8099/")).openConnection()|' "$SRC/com/flightframe/Net.java"
  grep -q 10.0.2.2 "$SRC/com/flightframe/Net.java" || { echo "Net.java opens its connections differently now: fix this script"; exit 1; }
fi
"$T/aapt2" compile --dir "$R/res" -o "$B/res"
"$T/aapt2" link -o "$B/base.apk" -I "$J" --manifest "$R/AndroidManifest.xml" -A "$R/assets" "$B"/res/*.flat
javac -nowarn -Xlint:-options --release 8 -encoding UTF-8 -cp "$J:$C" -d "$B/classes" $(find "$SRC" -name '*.java')
jar cf "$B/classes.jar" -C "$B/classes" .
"$T/d8" --release --min-api 23 --lib "$J" --output "$B/dex" "$B/classes.jar" "$C"
cp "$B/dex/classes.dex" "$B/pack/"; cp -r "$R/libs/lib" "$B/pack/lib"
OUT=$B/flight-frame.apk; KEY=$R/debug.keystore
if [ "$1" = emulator ]; then
  OUT=$B/emulator.apk; KEY=; A=$L/conscrypt-android-2.10.0.aar; P=org/conscrypt/conscrypt-android/2.10.0/conscrypt-android-2.10.0.aar; SUM=ac0f6c1b6ae6625603b8f68bb1dd5b9120115d97f2428e98679bf97c3e520551
  mkdir -p "$L"
  for m in https://maven-central.storage-download.googleapis.com/maven2 https://repo1.maven.org/maven2; do echo "$SUM  $A" | sha256sum -c --status 2>/dev/null && break; curl -sfL -m 300 -o "$A" "$m/$P" || true; done
  echo "$SUM  $A" | sha256sum -c --quiet
  rm -rf "$B"/pack/lib/*; mkdir "$B/pack/lib/x86"; unzip -qoj "$A" jni/x86/libconscrypt_jni.so -d "$B/pack/lib/x86"
fi
(cd "$B/pack" && zip -qr ../base.apk classes.dex lib)
"$T/zipalign" -f 4 "$B/base.apk" "$B/aligned.apk"
if [ ! -f "$KEY" ]; then
  KEY=$L/throwaway.keystore; echo "signed with a throwaway key"
  [ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias key -dname CN=Test -keyalg RSA -keysize 2048 -validity 10000 2> /dev/null
fi
"$T/apksigner" sign --ks "$KEY" --ks-pass pass:android --key-pass pass:android --out "$OUT" "$B/aligned.apk"
ANDROID_HOME=$ANDROID_HOME python3 "$R/tools/check_api.py"
echo "built $OUT"
