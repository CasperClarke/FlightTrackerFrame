# Updating liveries without a release

**To draw something new, start at [docs/drawings](docs/drawings/README.md).** This page explains the file and how it gets to the frames.

The drawings and paint are a data file, `assets/liveries.txt`. Every version of the app comes with one, and a frame also looks for a newer one here:

```
https://github.com/CasperClarke/FlightTrackerFrame/releases/download/liveries-v1/latest.json
```

That is one release of this repository. It keeps the tag `liveries-v1`, and its files are replaced with every update. **It has to stay marked as a pre-release:** GitHub never makes a pre-release the latest one, and the latest release is where frames look for new versions of the app.

It looks between 2 and 5 AM, each frame at its own random time, once nobody has touched it for 10 minutes, or after three days if it is always off at that hour. **Update by itself** under **Settings > Frame** turns this off too. Nothing shows on the screen, and the app does not restart.

## The same aircraft from above

The file also holds what the map shows: about 280 aircraft from above, by type code, worked out from their real length, wingspan and engines. So a new side view, a new scheme and the view from above all arrive together. The lines are explained at the top of `tools/liveries/above.py`.

- **A new paint scheme** needs nothing extra. The app reads its colors from above off its side view: body from nose to tail, fin, engines and winglets.
- **Where that comes out wrong,** such as a stripe that is only on the side, give the paint a `top` with the right colors. The Piper Cub in `houses.py` is an example.
- **A new aircraft type** gets one line in `above.py`: its length, wingspan, hull width, wing, tail and engines, or `like()` for a longer or shorter sister. `make_liveries.py` lists the types that have a name or side view but nothing from above. They keep their plain silhouette, in their paint.

Versions 1.1.0 and older skip these lines and draw their own silhouettes. A file without them leaves the app's own shapes in use.

## Landing gear, lights and propellers

The side views also know their wheels, lights and propellers. `tools/liveries/gear.py` explains the lines, which start with `G`.

- **A new paint scheme** needs nothing extra.
- **A new shape** gets one line in `GEAR`: the aircraft's length, how far its belly is off the ground, and where the nose and main wheels stand, all in meters. If its wheels are part of the drawing, add its name to `FIXED` instead. `make_liveries.py` lists shapes that have neither. They still work, without wheels or lights.
- **Lights place themselves:** wing tip, tail, red beacons, landing light and taxi light. Put one that lands wrong right in `LAMPS`. Shapes in `AIRBUS` and `LIGHT` flash their strobes twice in a row, the others once.
- **Propellers and rotors** drawn with `prop()`, `blades()` and `tailrotor()` turn by themselves. Give the number of blades in `BLADES` when it isn't three.

Whether the wheels are down and which lights are on is up to the app: `Stage.java`. Versions 1.3.0 and older skip these lines, so there the wheels stay up and propellers stand still. A file without them leaves the app's own in use.

## Rockets and launch pads

`tools/liveries/rockets.py` has a line for each kind of rocket: sizes, colors, what is on top, boosters, flame, rough times, whether it lands, and its launch pad. The top of that file explains the lines, which start with `K` and `J` in the livery file.

- **A new rocket** gets one line in `ROCKETS`, with the name that [Launch Library](https://ll.thespacedevs.com/2.3.0/launches/upcoming/?mode=detailed) uses. Without one the frame draws a plain white rocket.
- **A changed rocket or pad** needs only its line changed: which kind of pad, when it starts to move, how far and how fast.
- **Something that isn't there yet,** such as a new arm, a tower or a stripe, goes into `PIECES`: a shape, a color, and how it turns or moves at which second.
- **A spacecraft or station** is in `tools/liveries/spacecraft.py`, traced from photos; its lines start with `E`. The names the app asks for: `Crew Dragon` (the capsule alone), `Crew Dragon up` (as it flies in space and on its rocket) and `Crew Dragon chutes`, the same for `Starliner` and `Orion`; `Soyuz`, `Shenzhou` and `Gaganyaan` alone, with `chutes` or, for one flying on its own, `up`; the cargo ships `Dragon`, `Cygnus`, `Progress`, `HTV-X`, `Tianzhou` and `Dream Chaser`, each with `up` (its solar cells spread) and, for those that ride under a nose cone, `load` (folded, shown once the cone is off), which `Soyuz` and `Shenzhou` have too; and stations by their number: `25544` the Space Station, `48274` Tiangong, `20580` Hubble. Whatever has no line keeps the simple shape in the app.
- **A new spacecraft** needs nothing but its drawings (from version 1.10.0 on), named as its missions, orbits and landings in the lists begin: with `Mengzhou load`, `Mengzhou up`, `Mengzhou` and `Mengzhou chutes` the frame shows it on its rocket, on its own in orbit, and coming home. `chutes` also says that it carries a crew. A drawing with the number of a new station, if CelesTrak's list of stations has it, puts that on the map, with the ships docked there and when it passes over home.
- **Good photos:** [NASA's image library](https://images.nasa.gov). Photos are only looked at, never put into the app.
- **How a rocket looks up close** is in `tools/liveries/rocketart.py`: its stages, nose cone and boosters, made from its line in `rockets.py` plus what `LOOKS` adds from photos (bands, flags, lettering, soot, engines). Their names are the rocket's with `first`, `second`, `top`, `crew` (the nose cone with an escape tower) or `booster`. A rocket without an entry in `LOOKS` still gets shading, seams and engines. Photos are only looked at, never put in the file; the numbers of NASA's photos are beside each rocket. `LL` means the photo that Launch Library shows for it, under rocket configurations; Neutron, Terran R, Nova and Long March 10 haven't flown there yet, so those follow the makers' own pictures and need another look after their first flight.
- **On its rocket** a Starliner or Orion is `Starliner launch` or `Orion launch`, with what it throws off on the way.
- **For the monthly update:** compare the list with the coming launches, and look for rockets that fly for the first time, new pads and changed ones.

- **Landing places** are in `tools/liveries/places.py`: the drone ship, the landing pad, the tower that catches Starship's booster, and ships or pads with a look of their own, by name. The top of that file lists what else can be drawn: legs, steering fins, what a rocket stands on. Used from version 1.14.0 on.

Only the app itself can change these, with a new version: smoke, how the stages turn and when they burn, what a word typed into the search brings up, and the built-in kinds of pads apart from their numbers. A new kind of pad can be put together with `none` and `PIECES`.

### Lists

`tools/liveries/tables.py` has what goes with the drawings and isn't one, in lines `Q`: names of launch sites and the tilt of orbits from there, how crews come home and where, colors of flames, how legs open, the measures of the catch tower, the aircraft worth pointing out (`assets/rare.txt`) and those of the world tour (`assets/tour.txt`), and the sea chart with corrections. The top of that file explains them. Lines `Q calls`, when ships call where, come from `ship_calls.py`: docs/drawings/ports.md, part 8. A line there goes before the app's own copy. A wrong line is left out by itself, an unknown kind is skipped. Versions before 1.14.0 skip them all.

Versions 1.7.0 and older skip lines `K` and `J`; they don't show launches. Version 1.8.0 skips those that start with `E`. A file without them leaves the app's own rockets in use, and a line that is no good is left out by itself.

## Cruise ships and ports

`tools/liveries/ships.py` explains how a ship is drawn, 1000 units long whatever its real length. The file has a line `W` for each class, a line `B` for each ship, a line `D` for each port and a line `I` for what stands behind the ships there.

- **A new ship of a known class** gets one entry in `ship_fleet.py`: its MMSI number, name, class and year, and its own paint. Ships are looked up by their number, because the names they send are cut short and vary.
- **A new class** is a pair of functions, from the side and from above, in the file of its line (`ship_carnival.py`, `ship_lines.py` for Celebrity, Princess and Holland America, `ship_more.py` for Disney and Margaritaville at Sea, `ship_fine.py` for Cunard, Viking, Oceania, Azamara and Regent, `ship_lux.py` for Explora, Silversea, Seabourn, Crystal, Ritz-Carlton, Four Seasons and the older Regent ships, `ship_euro.py` for AIDA, Mein Schiff, P&O and Costa, `ship_small.py` for ships with sails, yachts, river ships, Viking's expedition ships and the older Silversea ships, `ship_rest.py` for Disney Adventure, Hapag-Lloyd and what else completed the big companies' fleets, and so on), and an entry in `CLASSES` with its real length and width.
- **A sister that differs** gets the difference as a switch of the class, or in her own paint, which is drawn on top where the class says `own`.
- **Trace from several photos.** One photo can show parts of another ship behind it. Everything on deck has to stand on something: use `dome()`, `tower()`, `cage()` and `slidetower()`, which are given the height of the deck under them.
- **A ship that was lengthened** is `longer()`, and a shorter sister of the same height is `tall()`. Every class needs a name of its own in `CLASSES`: a second one with the same name silently replaces the first.
- **Painted hulls:** look at bow and stern of every new ship for windows that the paint or a dark hull hides, and put them on top with `bowports()`.
- **A port** is a line in `ship_ports.py`: its code, name, place, and other ways that ships write it.
- **Where the lines tie up** is in `ship_berths.py`, the last field of a line `D`: `Carnival:25.77926,-80.17498,115;*:...`, the lines, the middle of the ship there, and where its bow points; `*` is any line, the most usual berth comes first. The app takes the first free one for a ship nobody hears. Best measured from a ship lying there: its reported place, moved from the antenna to the middle with `to_bow` and `to_stern`. Neighbors have to be a ship's length apart, and none may lie on land. Versions 1.12.0 and older skip this field.
- **How ships come in** is in `ship_tracks.py`, for each berth: places from the open sea to beside it, `lat,lon` after `lat,lon`. In the file they follow the course of the berth: `Carnival:25.77926,-80.17498,115,25.7681,-80.0701,25.7611,-80.1270,...`. Leaving is the same the other way round. The app moves ships along it while nobody hears them. Look at each on an aerial photo: never over land, a jetty or the wrong side of an island.
- **Where they turn** is in `BASINS` of the same file, the field after the berths: `25.7826,-80.1808,0 1 2 3 4 5;...`, the middle of the basin and the berths that use it, counted from 0. A ship that will point back to the sea turns there before it backs in; one that came in bow first backs out and turns there when it leaves. Which way round: as it says itself, else as usual (the course of the berth), but the other way with 15 knots or more of wind from behind. A ship of 345 m has to fit in all round.
- **Where they anchor**, in ports with boats instead of a pier: rows of `ship_berths.py` that end in `a`, with the course -1 because a ship at anchor swings with the wind. They go into the field after the basins, written like berths, with a track too. Apps before 1.14.0 skip it.
- **What stands behind a port** is a function in `ship_shores.py`, entered under the port's code in the table at the end of its part: one thing people know the place by, not a whole city. It is 1000 units wide, heights count up from the water, and there is room up to 330. The quay and the ship hide the lowest 60 or so, so the landmark has to stand higher than that. Everything stands on something, a bird sits on a branch of a tree, and lettering has to fit. A port without one shows open water. Versions 1.10.0 and older skip these lines.

- **Own paint, name and details.** A class drawing has two places for what only one ship has: `["paint"]` right after the hull, for hull art, and `["own"]` at the end, for the name and what differs from the sisters. In a ship's own steps, those before `SPLIT` (`["-"]`) go to the first and the rest to the second. So windows stay visible on top of the paint. `["clip", path]` to `["unclip"]` keeps art inside the hull.
- **Names and signs** have to stay clear of windows, doors and the hull's edge: `fit()` picks the size for the room there is.
- **Look at the date of a photo.** Ships get new funnels, slides and paint in refits; draw how a ship looks today.

### Places worth seeing

A ship that sails through the Panama Canal, to a glacier or along a fjord has that place behind it on its card, with things that move, and the world tour likes to stop there. All of it is in `ship_scenes.py`, from version 1.21.0 on; older versions skip it.

- **A place** is a row of `SCENES`: its name, a line of text, circles of `lat,lon,km`, the drawing behind it, and what moves: `locks`, `calve`, `erupt`, `floes`, `penguins`, `whale`, `birds`, `boats`, `buoys`, `ferry`, `freighter`, and `water` in two colors for calm water instead of waves. The first row that fits counts, so small places stand before wide ones.
- **Its drawing** is a function in `DRAWINGS`, made like those behind a port, 1000 wide and up to 330 high. Several places can share one.
- **How ships sail through** is a row of `passes()`: the words that schedules have for it, the usual hours, the path, and how the time is spread along it. A ship that nobody hears follows it when its schedule has such a visit; through a canal it does so always. Look at the path on a satellite photo: never over land.
- **When ships go there** comes with the schedules: a stop like `*canal` or `*hubbard` in `plans.txt`, and the rows with a `*` that `tools/look/calendars.py` writes for Alaska.
- Look at it with `bash tools/look/look.sh scene OUT.png hubbard "gatun,night,rain=Norwegian Sun@10"`.

A new place needs no new version of the app. A new kind of movement does.

Ship drawings, ship names and numbers, and ports all come with this file. Only the app can change how waves, piers and ropes move, which kinds of drawing steps there are, and how a place is estimated. Mistakes in the sea chart are corrected with `FIXES` in `tables.py`.

Versions 1.9.1 and older skip these lines. A file without them leaves the app's own ships in use; one with a ship that can't be drawn is refused.

## What a frame checks

It takes a file only when all of this holds, and otherwise keeps the one it has:

- Its number is higher than that of the app's own file and of the last download.
- The download matches the checksum in `latest.json`, and the file carries the same number.
- It has at least 80% as many shapes, paints, tail numbers, names, rockets, spacecraft, ships and ports as the frame has now, and everything it refers to is there. So a few can go, but not a whole kind. From version 1.14.0 on the same goes for landmarks of ports and each kind of list. (Version 1.10.0 doesn't count rockets and spacecraft, and takes a file without any ships.)
- It is at most 12 MB unpacked. Version 1.10.0 and older take 6 MB and otherwise keep the file they have.
- Its subway cars, if it has any, are at least 80% as many lines as the frame has now, and each can be drawn. A file without any leaves the app's own in use.
- The frame can draw every shape, from the side and from above, and every paint in it. This happens in the background, at a small size.

A file that fails three times is left alone. An app release with a higher number replaces the download.

The file holds drawings and names, never code. The checksum catches damaged downloads, not a bad publisher: anyone who can publish a release in this repository can change the pictures on every frame.

## Publishing

**Build only from the code of the newest released app, with a number above the public one** ([latest.json](https://github.com/CasperClarke/FlightTrackerFrame/releases/download/liveries-v1/latest.json)). Newer apps need lines that older code doesn't write, refuse a file without them, and say nothing: 1.14.0 needs `Q` lines, 1.15.0 `Q pace`, 1.18.0 `Q way`, 1.19.0 `Q been` and `Q listed`, 1.20.0 `Q page`, 1.21.0 `Q scene` and `Q pass`. Older apps skip lines they don't know. So add lines, and never change what an old one means.

1. Change the drawing in `tools/liveries/` and look at it with `tools/look/look.sh`.
2. `python tools/make_liveries.py` builds the file and raises its number, also when nothing else changed: to only look, put the old one back with `git checkout assets/liveries.txt`. Then `bash tools/look/look.sh check`: no line may say `WRONG`.
3. `python tools/publish_liveries.py` packs it into `release/liveries/` and prints the commands that publish it.
4. Run those commands in that order. The first time, one of them creates the release. The new file goes up before `latest.json`, so no frame is ever sent to a file that isn't there.
5. Check that the latest release is still the app's:
   ```powershell
   gh api repos/CasperClarke/FlightTrackerFrame/releases/latest --jq .tag_name
   ```

To take back a livery, change it and publish again: frames never go back to a lower number.

If the app ever needs a file that older versions cannot read, raise the number after `V` in `make_liveries.py` and in `LiveryFile.java`, and use a new release `liveries-v2`. Older versions keep reading `liveries-v1`.
