# Drawings: start here

Everything the frame draws of planes, rockets, spacecraft, ships and ports comes from one data file, `assets/liveries.txt`. Frames fetch a newer one at night by themselves, so a new drawing needs no new version of the app. This page says where things are and in which order to work. Then read the page for the kind you are drawing:

| Kind | How it is made |
|---|---|
| Planes: paint, side views, views from above, wheels, lights, propellers | [planes.md](planes.md) |
| Rockets, launch pads and how they move, spacecraft, stations, landing places, launch sites | [rockets.md](rockets.md) |
| Cruise ships | [ships.md](ships.md) |
| Ports: berths, the way in, turning basins, anchorages, landmarks, the sea chart | [ports.md](ports.md) |
| Trains, what passes behind them on the card, platforms | [trains.md](trains.md) |
| Subway cars and streetcars, tunnels and stations | [metros.md](metros.md) |

How frames fetch and check the file, and how it is published: [LIVERIES.md](../../LIVERIES.md).

## What is where

Never edit `assets/liveries.txt`. `python tools/make_liveries.py` builds it from `tools/liveries/` and raises its number. The format of each kind is explained at the top of its file.

| Line | What | Made in |
|---|---|---|
| `S`, `T` | side views, and which aircraft types use them | `shapes.py`, `private.py`, `nasa.py`; types in `RULES` of `make_liveries.py` |
| `O` | aircraft from above | `above.py` |
| `G` | landing gear, lights, propellers | `gear.py` |
| `A` | paint | `airlines.py`, `regional.py`, `frontier.py`, `special.py`, `houses.py`, `nasa.py` |
| `C`, `L`, `N`, `M`, `P`, `F`, `R`, `H` | which paint an aircraft gets: by callsign, owner, air force, fleet, tail number, maker | `make_liveries.py`, `houses.py`, `special.py` |
| `K` | rockets with their sizes, times and pads | `rockets.py`, `ROCKETS` |
| `J` | parts of pads and rockets, and how they move | `rockets.py`, `PIECES` |
| `E` | drawings of rockets, spacecraft, stations, landing ships and pads, the catch tower, Santa's sleigh | `rocketart.py`, `spacecraft.py`, `places.py` |
| `W`, `B` | classes of ships, and each ship with its numbers and paint | `ships.py`, `ship_*.py`, `ship_fleet.py` |
| `D` | ports with berths, ways in, basins, anchorages | `ship_ports.py`, `ship_berths.py`, `ship_tracks.py`; worked out with `tools/ports/` |
| `W` | the boats of ships at anchor | `ship_boats.py` |
| `I` | what stands behind the ships in a port, and at a place worth seeing (`at-...`) | `ship_shores.py`, `ship_scenes.py` |
| `Q scene`, `Q pass` | places worth seeing at sea, what moves there, and how ships sail through | `ship_scenes.py`; see [LIVERIES.md](../../LIVERIES.md#places-worth-seeing) |
| `X`, `Y` | locomotives and cars, and which route usually runs what | `trains.py` |
| `ZL`, `ZP`, `ZR` | what passes behind a train, the far part also behind an aircraft and behind ships in ports without a drawing, and platforms | `landscapes.py` |
| `U` | what passes behind an aircraft: airports, runway, apron, fields, sea, clouds | `airside.py` |
| `ZS`, `ZT` | stations, and the tracks between them | `tracks.txt`, made with `tools/tracks/` |
| `ZV` | routes of trains where the world tour stops | `trains.py` |
| `mV`, `mF`, `mD`, `mB` | subway cars, which numbers they have, what a line usually runs, tunnels and stations | `metros.py` |
| `Q` | lists: launch sites, orbits, crews' ways home, flame colors, legs, the catch tower's sizes, aircraft to point out, the world tour, the sea chart, when ships call where | `tables.py`; `assets/rare.txt`, `assets/tour.txt`; `ship_calls.py` with `calls.txt` |

An older app skips lines it doesn't know. A new kind of line therefore needs a new letter (the large ones are all taken: a small one) or a new name in `Q`, never a changed old line. `Q`, landing places, legs and the sleigh are used from version 1.14.0 on, `E` from 1.10.0, `I` from 1.11.0, `K` and `J` from 1.8.0.

## What still needs a new version of the app

- **Planes:** when wheels, lights and landing light come on, how they glow, how fast propellers turn (`Stage.java`, `Lights.java`).
- **Behind planes:** how large, how fast and at which height each picture is there (`PlaneScene.java`), and which kind of land is where (`assets/lands.bin`, `tools/make_lands.py`).
- **Rockets:** smoke, how stages turn, burn and part, the glow of a capsule coming home, the built-in kinds of pads apart from their numbers. A pad of kind `none` with `PIECES` can be anything else.
- **Ships and ports:** waves, how the small boats move, the anchor chain, quay, ropes, gangways and lamps, what can move at a place worth seeing (`ScenicArt.java`), the weather in the picture (`Skies.java`), and how a place is worked out when nobody hears a ship (`SeaArt.java`, `Ship.java`, `Approach.java`).
- What a word typed into the search brings up, Santa's way around the world, sounds, the list of airports.

The app also has its own copy of most lists, for a file without them. When a version of the app is made anyway, bring them up to date.

## Order of work

1. **Find out what is missing:** `python tools/look/missing.py planes`, then `rockets`, then `ships`. It compares the file with what flies, launches and sails now. Then the news, as each page says.
   Then the ports' calendars, every month even if nothing else changed: [ports.md](ports.md), part 8.
2. **Choose.** Every rocket, pad or spacecraft that flies in the next 45 days and has no drawing. Of the rest a few a month: aircraft types without a drawing first, then the liveries of busy airlines, then ships and ports that are often around the USA. If nothing changed, change no drawing.
3. **Look at photos**, by the rules below.
4. **Draw.** Copy the nearest existing entry and change it.
5. **Look:** `bash tools/look/look.sh build`, then draw what you changed, for example `bash tools/look/look.sh plane /tmp/a.png b738:SWA`. Without arguments it lists its commands. It uses the app's own code, so this is what a frame shows. The first time it fetches an Android simulator, about 1 GB. Hold the picture beside a photo that you did not draw from, and correct.
6. **Compare:** `git diff assets/liveries.txt` may only show what you meant to change.
7. **Check:** `bash tools/look/look.sh check`, about 5 minutes. It draws everything, and has this version and the two newest released ones take the file the way a frame does. No line may say `WRONG`. Never publish without it: a file with one bad line is refused by every frame, and nobody notices.
8. **Publish** as LIVERIES.md says.
9. **Write down** in the right page what you learned, and what you left out and why.

## Photos

- Never draw from memory or from a description alone. A cargo ship that is described as white turned out to be wrapped in gold foil.
- Look at the date. Paint, funnels, pads and noses change. Use one of the last months, and both sides if they differ.
- Photos are only looked at. None goes into the app, the file or this repository. Note beside an entry where you looked, such as a NASA number.
- Respect sites that don't want to be read by programs, and wait between questions. Stop at a robot check; a person has to decide what to do then.
- Nothing about the people who own or work on a frame goes into any request.

## The look we want

- **The real thing, simplified.** Clean flat shapes, soft shading on round hulls, few details but the right ones. Slightly cartoony is fine, a plain gray tube is not, a photograph neither.
- **Shape before paint.** A wrong hump, nose or funnel is seen at once, a missing stripe hardly ever.
- **Sisters must be told apart** where they really differ.
- **Lettering** only where a photo shows it or it is certain. All of it inside the shape, right way round, never over windows or doors. No badges of a single flight.
- **Nothing floats.** Everything stands on something or hangs from something.
- **What already looks right stays.** Changing one drawing must not change another.
