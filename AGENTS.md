# Flight Frame: start here

An Android app for a cheap 10-inch photo frame. It shows live aircraft, cruise ships, passenger trains and rocket launches over satellite imagery, all day, with nobody touching it. Everything runs on the frame: no server, no keys, no accounts. About a dozen frames are in people's homes and update themselves at night, so **whatever is published reaches them within a day, without anybody looking at it first**.

Plain Java in one package, drawn by hand on a `Canvas`. No Gradle, no AndroidX, one library (Conscrypt).

**Newest version: 1.24.0** (January 2, 2027). It brings livery file 2027010107 along, with the city trains; the published one is still 2027010105. Passenger trains (since 1.21.0), city trains, watched stations and roads are switched off until somebody turns them on in the settings. Look at the [releases](https://github.com/CasperClarke/FlightTrackerFrame/releases) for anything newer.

## Read before you start

| When | Read |
|---|---|
| Any change to the app: what the frame can take, how big files may get, how often each service may be asked | [docs/limits.md](docs/limits.md) |
| Before saying that something works | [docs/testing.md](docs/testing.md) |
| Drawing, touch, memory, requests, times, settings text, ships nobody hears | [docs/lessons.md](docs/lessons.md): what already went wrong, and why the code is as it is |
| A plane, rocket, ship or port, its paint or its schedule | [docs/drawings/README.md](docs/drawings/README.md) |
| The livery file: format, what a frame refuses, publishing | [LIVERIES.md](LIVERIES.md) |
| A new version of the app, or taking one back | [RELEASING.md](RELEASING.md) |
| What the app does, all data sources with their terms, which file does what | [README.md](README.md) |
| Alexa | [alexa/README.md](alexa/README.md) |

## First hour

On Linux, or on Windows in WSL (on Windows itself, `build.ps1` builds the app):

```bash
bash tools/build.sh             # build/flight-frame.apk. The first time it gets about 1 GB into /tmp/flightframe-look
bash tools/checks/run.sh        # the rules, seconds
bash tools/sim/sim.sh StayTest  # the app on a simulated Android 6. Without a name: all, 4 minutes
git status                      # has to be clean: none of these change the repository
```

Then look at it in the emulator: [docs/testing.md](docs/testing.md), part 4. Most of the work is in `MapView.java` (camera, touch, drawing), `Tracker.java` (what is followed), `Feed.java` and `Net.java` (requests), `Ship.java` and `Ships.java`. Comments in the code say why, not what; keep that up.

## How we work

- **Plan first.** Write down what will change and let an owner agree before you change the app.
- **Look at `main` before every step.** Others merge without notice. Pick the version number last.
- **One pull request per version**, each part a commit of its own, so that any of it can be taken out.
- **Owners decide.** Merging to `main`, publishing an app and publishing a livery file each need an owner's OK.
- **Test on Android 6 only.** That is what all frames run.
- **Say what you didn't test.** Above all: whether it ran on a real frame.
- **Free, without a key, and allowed.** That goes for every source. A site that refuses programs, by its terms, robots.txt or an answer like 403 or 429, is left alone; we don't get around it. The sources' terms make the app non-commercial.
- **This repository is public.** Keep out people's names, addresses, home airports, tail numbers of friends, and above all `debug.keystore`, the key that signs updates.

Keep these pages true: a change that alters a number, a rule or a step changes its page in the same pull request.
