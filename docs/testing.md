# Testing

Five layers, from seconds to hours. Each finds what the one before can't:

| | Layer | Shows | Can't show |
|---|---|---|---|
| 1 | `tools/checks/run.sh` | the rules: 13 checks of what still changes: the world tour, landings, trains, city trains, roads, ships' schedules, places worth seeing, searches, requests | anything with a screen |
| 2 | `tools/sim/sim.sh` | the whole app on a simulated Android 6 (Robolectric): taps, where the map goes, cards, settings, the world tour | how it looks, speed, memory, blur |
| 3 | `tools/look/look.sh` | drawings as the app draws them, and whether frames accept the livery file | the rest of the app |
| 4 | `tools/sim/emulator.sh` | a real Android 6.0 with the frame's screen and 1 GB: looks, blur, memory, slow calls, crashes | the speed of the frame's graphics chip, its memory, 16-bit color |
| 5 | a real frame | everything | |

**What to run:** the short set before every release, and the rest only for the part of the app that changed:

| Changed | Also run |
|---|---|
| world tour (`Tour`, `Recall`, what `Tracker` does for them) | `sim.sh TourTest`, `sim.sh RecallTest` |
| where the map goes, touch, buttons (`MapView`, `Tracker`) | `sim.sh StayTest`, `sim.sh KeepTest`, `sim.sh StepTest` |
| the planes and airports page in the settings | `sim.sh ListTest` |
| the switch for aircraft, or what stops with it | `sim.sh PlanesTest`, `sim.sh TapTest planesOff` |
| heights, and how aircraft land (`Pressure`, `Touchdown`, `Plane`) | `run.sh TouchdownChecks`, `sim.sh CardTest landing` |
| pictures on cards, places worth seeing, weather on cards | `sim.sh CardTest`, `sim.sh PlaceTest`, and look at them in the emulator |
| Other cities (`Transit`, `Gtfs`, `make_city.py`) | `run.sh CitiesChecks`. It writes its own answers; a new city also needs a look at a real one, at rush hour |
| Pittsburgh (`Permit`, `Timetable`) | `run.sh CitiesChecks`, `sim.sh PermitTest`: both with made-up data, as the real one may not be in this repository. After a change to `Timetable` or `make_city.py` compare the two with the real timetable: `CitiesChecks gtfs.zip OUT` against `make_city.py pittsburgh gtfs.zip`. Then accept the terms in the emulator, and wait for the lines |
| Watched stations (`StationNews`), what rests the map | `sim.sh StationTest` |
| Boston's trains (`City`, `Subway`), subway cars (`Metro`, `MetroScene`, `metros.py`) | `run.sh BostonChecks`, `sim.sh MetroTest`, and `look.sh metro` |
| Roads (`Roads`, `make_roads.py`) | `run.sh RoadsChecks` and `sim.sh RoadsTest`; then the map in the emulator around New York at zoom 8.5, where there are the most |
| the screen's brightness, the night clock, their settings | `sim.sh NightTest` |
| a drawing, a list, the livery file | layer 3 |
| something that is drawn on the map, moves, is asked often or takes memory | layer 4 longer: compare with `main` with the same moves |
| code whose test was removed | bring it back: [Removed tests](#removed-tests) |

**A test is here because something broke, or still could.** One that hasn't failed for a long time, for code that nobody has touched for a long time, goes. Four stay whatever their age, because a frame that fails there can't be reached any more: installing an update, the update at night, starting with the settings of the version before, and memory.

Layers 1 to 4 need bash, Java 17 or newer, Python 3, curl, zip and unzip. On Windows use WSL for them. What they download goes to `/tmp/flightframe-look` and `/tmp/flightframe-emulator` (`$LOOK` and `$EMU` change that). None needs the signing key, and none talks to the live services unless part 4 says so.

## 1. Rules

```bash
bash tools/build.sh && bash tools/checks/run.sh      # or: run.sh TourChecks
```

Every line says `ok`. A new rule gets its check here: the classes with rules don't touch Android, so that they run without it. A new file `...Checks.java` is found by itself.

## 2. Behavior

```bash
bash tools/sim/sim.sh release         # before every release: 16 tests, about 1 minute
bash tools/sim/sim.sh                 # everything: 88 tests, about 4 minutes with 4 cores. 1.5 GB of memory for each at a time, $JOBS at a time
bash tools/sim/sim.sh StayTest        # those of one class
bash tools/sim/sim.sh StayTest port   # one
```

It compiles by itself when something changed. **What passed isn't run again until the app or that test changes:** after everything, `release` has nothing left to do, and after a commit that only raises the version's number neither has. `AGAIN=1` in front runs them anyway.

| Test | What it goes through |
|---|---|
| `StayTest` | closing a card, a ship, a launch or the search leaves the map where it is, and when it goes back |
| `KeepTest` | centering keeps the zoom |
| `TourTest` | the world tour: starting, stopping, what may interrupt it, how little it asks |
| `RecallTest` | the list of the tour's last stops |
| `StepTest` | nothing jumps from one picture to the next. |
| `PlaceTest` | a ship in the Panama Canal and at every other place worth seeing, with every kind of weather |
| `CardTest` | the moving picture on a plane's card: its place, how often it is drawn, that its pictures go when the card closes, and a landing without a report for a minute |
| `StationTest` | watched stations: what is heard and shown when trains come and go, the button on the card, the list in the settings, and how often a city elsewhere is asked |
| `MetroTest` | the moving picture on a subway train's card: its cars, the tunnel, the station, that its pictures go when the card closes, new, old and spoiled livery files, that trains nobody hears of any more leave the map, and that two long-distance trains never share a track in a station |
| `ListTest` | the planes and airports on one settings page: adding, removing, Undo, and scrolling to its end |
| `NightTest` | dimming and the night clock, each without the other, the slider, and the settings of 1.21 |
| `TapTest` | presses everything there is, with ships on, with ships off, with aircraft off, and upright |
| `PermitTest` | Pittsburgh's terms: nothing is asked before they are accepted |
| `RoadsTest` | interstates and roads on the map |
| `PlanesTest` | aircraft switched off and on: what it lets go of, what stays, and its settings page |

Write a new one by copying the nearest. `Base.java` has the helpers: a made-up sky, `heard` for a ship, `touch`, `wait_`, `is(what, seen, expected)`. What several classes need goes into a class without tests, like `StayBase` and `TourBase`: **never let a test class extend another one**, or JUnit runs the other's tests once more with it.

- **The simulator doesn't drive the map by itself.** `Eye.java` draws it, and `GlShadow.java` plays a graphics chip that accepts everything. `GL=broken bash tools/sim/sim.sh` tries the way without the chip.
- **Ships are estimated in real seconds,** so a ship test really has to wait. Count ships and ports from the same `assets` the app was built with.
- **Give a test class a name that no class of the app has.** Both are in one package, and the test's would replace the app's.
- **Something fails now and then?** Don't run it until it passes, find out why: run it 10 times at once, and it mostly fails for sure. What it was so far: a ship reported without `heard` is only in its place up to ten real seconds later, and the tour left it again.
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

The short set, on the commit that will be released:

1. `bash tools/checks/run.sh`, `bash tools/sim/sim.sh release` and `bash tools/look/look.sh check`, each with what the table at the top names for the parts that changed. Once, on the finished code: if nothing but the version's number changed since they passed, they count.
2. The app's file: `unzip -l build/flight-frame.apk` shows no `\` in a name, and `python3 tools/check_api.py` says `all exist`.
3. An emulator with the version before, settings changed, tails and ships watched. Install the new one over it: all of that is still there, and it starts. This is both the update and the start with old settings.
4. On the same emulator `emulator.sh busy 60` and `emulator.sh memory`: nothing crashed, and the memory comes down again.
5. If `Updates`, `Overnight` or anything about installing changed, or something new runs at night: let an emulator or a frame update itself overnight.
6. Write into the pull request what was tested, with numbers, what wasn't, and what failed.

Then [RELEASING.md](../RELEASING.md).

## Removed tests

Removed after 1.21.0. As far as we know none had failed since 1.17.0, and the code of the first group hasn't changed since before 1.17.0. **If you change that code, bring its test back first:** `git checkout v1.21.0 -- tools/checks/StageChecks.java`.

| Gone | Belongs to | Why |
|---|---|---|
| `StageChecks`, `ShortFinalChecks`, `LandingChecks`, `GoAroundChecks` | `Stage`, `Landings`, `GoArounds` | code unchanged |
| `OnwardChecks`, `FlightChecks`, `TroubleChecks`, `LogChecks` | `Onward`, `Ways`, `Flights`, `History`, `Route`, `Trouble`, `FlightLog` | code unchanged |
| `DistressChecks` | `Distress` | code unchanged |
| `LineChecks`, `SpokenChecks`, `MqttChecks` | `Alexa`, `Line`, `Spoken`, `Mqtt`, `HomeAssistant` | code unchanged |
| `RadarChecks`, `SunChecks`, `TimesChecks`, `ReportChecks` | `Radar`, `Clouds`, `Sun`, `Times`, `Report` | code unchanged |
| `SantaChecks`, `MovesChecks` | `Santa`, `Moves` | code unchanged |
| `ZoomTest` | the automatic zoom in cruise, in `Tracker` and `MapView` | that part unchanged |
| `StayTest` `santa`, `log` | Santa, the flight log | code unchanged |
| `StepTest` `home`, `airport`, `atSea`, `cozumelFlying`, `crowdFlying`, `listsUpright`, `wayUpright`, `oldSpot`, `wild1`, `wild2`; `KeepTest` `home` | `-` and `+` in more places | the same as the ones that stay, and `TapTest` presses everything |
| `TourTest` `button4`, `failing`, `flight`, `nextNone`, `placePlane`, `redraw`, `staySetting`, `tapButtonMine`, `tapSetting`, `tapSettingShip`, `watchSetting` | the world tour | variants of a test that stays |
| `TourTest` `look` | | only printed, checked nothing |

Removed after 1.23.0, by the same rule. They are all in 1.23.0: `git checkout v1.23.0 -- tools/checks/SpaceChecks.java`, or copy the one method from `git show v1.23.0:tools/sim/TourTest.java`.

| Gone | Belongs to | Why |
|---|---|---|
| `AnnouncerChecks`, `SpaceChecks` | `Announcer`, `Launch`, `Orbit`, `Rocket`, `Homecoming` | code unchanged since before 1.17.0 |
| `KeepTest` `coast` | the automatic zoom behind ships, in `Harbor` | code unchanged since 1.15.0. It failed 3 of 8 times on 1.22.0 (#43) and never in 25 on 1.23.0; probably for the reason under "Something fails now and then?", which wasn't proven |
| `StepTest` `cozumel`, `miami`, `tour`, `upright` | `-` and `+` at ports and ships | `crowd` presses them at a port and its ships, `TapTest` `upright` presses everything |
| `TourTest` `count` | how much the tour asks | only printed the numbers. `usual`, `chosen` and `listed` check them |
| `TourTest` `tapButton`, `tapButtonShip`, `watchButton` | Follow and Watch on another card during the tour | `stayButton` and `picked` do the same |
| `TourTest` `pickedShip` | a ship picked during the tour | `ships` and `search` do the same |
| `TourTest` `back` | a stop that is quiet for a while | `early` does the same, but for the moment it is heard again |
| `TourTest` `takesOff`; `RecallTest` `landed` | a stop that takes off or lands | `RecallTest` `events` is the same flight with more to check; `lands` now also looks at the list |
