# Testing

Five layers, from seconds to hours. Each finds what the one before can't:

| | Layer | Shows | Can't show |
|---|---|---|---|
| 1 | `tools/checks/run.sh` | the rules: 29 checks of destinations, landings, searches, orbits, ships' schedules, the Panama Canal, time zones | anything with a screen |
| 2 | `tools/sim/sim.sh` | the whole app on a simulated Android 6 (Robolectric): taps, where the map goes, cards, settings, the world tour | how it looks, speed, memory, blur |
| 3 | `tools/look/look.sh` | drawings as the app draws them, and whether frames accept the livery file | the rest of the app |
| 4 | `tools/sim/emulator.sh` | a real Android 6.0 with the frame's screen and 1 GB: looks, blur, memory, slow calls, crashes | the speed of the frame's graphics chip, its memory, 16-bit color |
| 5 | a real frame | everything | |

**What to run:** 1 and 2 after every change to the app. 3 after every change to a drawing, a list or the livery file. 4 for anything that is drawn, moves, is asked often or takes memory, and before every release. 5 before a release if anybody has a frame at hand; if not, say so in the pull request.

Layers 1 to 4 need bash, Java 17 or newer, Python 3, curl, zip and unzip. On Windows use WSL for them. What they download goes to `/tmp/flightframe-look` and `/tmp/flightframe-emulator` (`$LOOK` and `$EMU` change that). None needs the signing key, and none talks to the live services unless part 4 says so.

## 1. Rules

```bash
bash tools/build.sh && bash tools/checks/run.sh      # or: run.sh SunChecks
```

Every line says `ok`. A new rule gets its check here: the classes with rules don't touch Android, so that they run without it. A new file `...Checks.java` is found by itself.

## 2. Behavior

```bash
bash tools/sim/sim.sh build              # after every change
JOBS=4 bash tools/sim/sim.sh             # everything: about 10 minutes with 4 cores. 2 GB of memory for each job
bash tools/sim/sim.sh StayTest port      # one
```

| Test | What it goes through |
|---|---|
| `StayTest` | closing a card, a ship, a launch or the search leaves the map where it is, and when it goes back |
| `KeepTest` | centering keeps the zoom |
| `ZoomTest` | the automatic zoom while a plane climbs, cruises and lands |
| `TourTest` | the world tour: starting, stopping, what may interrupt it, how little it asks |
| `RecallTest` | the list of the tour's last stops |
| `StepTest` | nothing jumps from one picture to the next. `wild1` and `wild2` press at random for 5 minutes each, and only run by name |
| `PlaceTest` | a ship in the Panama Canal and at every other place worth seeing, with every kind of weather |
| `CardTest` | the moving picture on a plane's card: its place, how often it is drawn, and that its pictures go when the card closes |
| `TapTest` | presses everything there is, with ships on, with ships off, with aircraft off, and upright |
| `PlanesTest` | aircraft switched off and on: what it lets go of, what stays, and the page that planes and airports share |

Write a new one by copying the nearest. `Base.java` has the helpers: a made-up sky, `touch`, `wait_`, `is(what, seen, expected)`.

- **The simulator doesn't drive the map by itself.** `Eye.java` draws it, and `GlShadow.java` plays a graphics chip that accepts everything. `GL=broken bash tools/sim/sim.sh` tries the way without the chip.
- **Ships are estimated in real seconds,** so a ship test really has to wait. Count ships and ports from the same `assets` the app was built with.
- **Give a test class a name that no class of the app has.** Both are in one package, and the test's would replace the app's.
- **Something failed while many ran at once?** Run it alone, three times, before you believe it.
- **Once with ships on, once with ships off.** A tap on empty water crashed 1.14.0's first build only with ships on.

## 3. Drawings and the livery file

`bash tools/look/look.sh` lists its commands; the order of work is in [drawings/README.md](drawings/README.md). `look.sh check` takes about 5 minutes, and has this version and the two newest released ones take the file.

**`look.sh build` rewrites `assets/liveries.txt`** with today's number, even if no drawing changed. Unless you are making a new file, put the old one back: `git checkout assets/liveries.txt`.

## 4. Emulator

With made-up traffic, the same every time and without using up anybody's allowance:

```bash
bash tools/build.sh emulator pretend
python3 tools/sim/traffic.py &                    # plays all services, on port 8099
bash tools/sim/emulator.sh start                  # about 2 minutes without /dev/kvm, less with it
bash tools/sim/emulator.sh app 39.74,-104.99,Denver
bash tools/sim/emulator.sh shot /tmp/map.png      # look at it
bash tools/sim/emulator.sh busy 60                # moves the map about
bash tools/sim/emulator.sh memory                 # against docs/limits.md
bash tools/sim/emulator.sh stop; kill %1
```

The map is green blocks there, because its pictures are made up too. N123TS crosses the country the whole time: watch it to try following. `bash tools/build.sh emulator` without `pretend` uses the live services; keep that short.

- **Memory:** note it after the start, after `busy`, and three minutes later. It has to come down again. For a leak, leave it on for an hour and compare.
- **Speed:** `emulator.sh memory` also prints `Skipped N frames`. Some at the start are normal (39 to 320 without KVM). Later ones mean that something slow runs on the main thread. Compare with `main` on the same computer; the numbers mean nothing by themselves.
- **Crashes:** `FATAL EXCEPTION`, `OutOfMemory` and `ANR` show up in the same place.
- **Practice:** type `LAUNCH`, `LANDING`, `BOOSTBACK`, `FALCON HEAVY`, `STARSHIP` or `SANTA` into the search.
- `pidof` on Android 6 lists every process; use `ps | grep flightframe`.
- The emulator needs Conscrypt's x86 library, which `build.sh emulator` puts in. The app of a release has none, and would show no satellite photos there.

## 5. A real frame

[Install on a frame](../README.md#install-on-a-frame) says how to connect one. `install.ps1 -Check` only looks.

**An app that you signed doesn't go over the released one:** Android refuses another key, and removing the app first loses its settings. So use a frame for testing, or have the owner who holds the key build it.

```bash
adb shell dumpsys meminfo com.flightframe                # memory
adb shell dumpsys gfxinfo com.flightframe                # time per picture, old way of drawing only
adb logcat -s FlightFrame                                # what the app says
adb shell setprop debug.flightframe.gpu 2                # logs how many pictures the chip draws; restart the app
adb shell setprop debug.flightframe.gpu -1               # draws without the chip; 0 goes back. Gone after a restart of the frame
```

Look at: the map at dusk (day and night pictures at once take the most memory), a busy airport close up, a slow drag and a quick fling, the globe, settings, a card with a ship in port, and the frame the next morning. Measured on a real frame with the drawing of 1.15: 17 to 18 pictures a second in a slow drag. A test app that let the chip draw everything got 27 to 29.

## Before a release

1. Layers 1 to 4, all of them, on the commit that will be released. Save what they print.
2. The app's file: `unzip -l build/flight-frame.apk` shows no `\` in a name, and `python3 tools/check_api.py` says `all exist`.
3. An update over the version before, on an emulator or a frame: settings, watched tails and ships are still there.
4. Write into the pull request what was tested, with numbers, what wasn't, and what failed.

Then [RELEASING.md](../RELEASING.md).
