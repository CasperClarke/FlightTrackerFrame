#!/bin/bash
# Reads what Crew Center, OnShore, Schiffsradar24, Cruise Port Live and the Caribbean Shore Excursion Planner say of the coming ten weeks into tools/liveries/plans.txt. For the monthly job.
#     ANDROID_JAR=.../android.jar bash tools/look/plans.sh [FOLDER]      FOLDER: keeps the pages; delete it for new ones
set -e
cd "$(dirname "$0")/../.."
KEEP=${1:-$(mktemp -d)}; OUT=$(mktemp -d); mkdir -p "$KEEP"
PROXY=$(echo "${HTTPS_PROXY:-}" | sed -E 's#.*//([^:/]+):([0-9]+).*#-Dhttps.proxyHost=\1 -Dhttps.proxyPort=\2#')
javac -nowarn -Xlint:-options --release 8 -encoding UTF-8 -cp "$ANDROID_JAR:libs/conscrypt-2.10.0.jar" -d "$OUT" $(find src -name '*.java') tools/look/plans/ReadPlans.java
java $PROXY $JAVA_TRUST -cp "$OUT:$ANDROID_JAR" com.flightframe.ReadPlans assets tools/liveries/plans.txt "$KEEP" tools/liveries/timetables.txt
rm -rf "$OUT"
