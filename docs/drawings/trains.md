# Trains

Passenger trains of Amtrak, VIA Rail and Brightline: every locomotive and car from the side (the card) and from above (the map), which route usually runs which of them, the landscapes that pass behind a train on its card, and platforms. Read [README.md](README.md) first, above all its rules for photos.

## How it is built up

Trains are painted like airlines: a few types, each in its railroad's paint. So one line `X` is one vehicle in one paint, and a line `Y` strings them together.

- `X` and `Y` are made in `tools/liveries/trains.py`, the format is at its top. 40 units are one meter for every vehicle, the front is on the left, and its length goes from coupler to coupler, so vehicles put end to end fit.
- A vehicle that looks backward is a line of its own, `name.r`. `back()` makes it and keeps the lettering readable: put a 1 at the end of its entry in `V`.
- `Y` uses the railroad and route as Amtraker spells them. The first line that fits wins, `*` is any. **The live data never says which vehicles a train has.** `Y` is what the route usually runs, and the card says "Usually".
- On the map a train is a locomotive and three cars in the colors of `Y` until zoom 12, and from there its own vehicles from above. While they are drawn larger than life, it still has only four, and gets the rest as the map gets close enough for their real length.
- `ZV` has the routes where the world tour stops: first those worth it by day for what can be seen, then those worth it at any time. `SCENIC` and `FAST` in `trains.py`.
- `ZS` and `ZT` are the stations and the track between every two of them, from `tools/liveries/tracks.txt`: [tools/tracks/README.md](../../tools/tracks/README.md) says how it is made.
- `ZL`, `ZP` and `ZR` are made in `tools/liveries/landscapes.py`, explained at its top. Both pictures of a landscape have to go on at the right edge where they begin at the left one: use `hills`, `treeline` and `each`.

## What the livery file can do alone

Everything above, without an update of the app: vehicles, paint, which route runs what, landscapes with new letters, platforms, stations, tracks and the tour's routes. Versions without trains skip these lines. One with trains refuses a file that has less than 80% of its `X`, `Y` or `Z` lines.

Not in the file, so only with a new version of the app: `assets/rails.bin` (all other main lines and passing sidings, for detours), another source of positions, and how things move.

## Adding or changing something

1. What is new: routes in the live data that have no line of their own, new trains (Airo comes to more routes, one after the other), new paint. Look for press releases of the railroad and for photos of the last months.
2. Photos: search Wikimedia Commons for the type and the year. Look at three or more, from the side and from above (a bridge). Lengths and heights are published figures.
3. Draw with the pieces at the top of `trains.py`: `car()` for a coach, `charger()`, `genesis()` and `cowl()` for locomotives, `venture()` for Siemens cars. A new paint is often only a few lines.
4. `bash tools/look/look.sh build`, then `bash tools/look/look.sh train OUT.png "m alc42 vsleep" "s acela accoach"`: a landscape's letter and the vehicles before it, and below them both from above.
5. Look at it beside a photo you did not draw from. Windows show on dark paint (`panes()` gives them a pale frame), lettering is whole and never over a window or a door, nothing floats.
6. `bash tools/look/look.sh check`.

Keep lines short, every frame loads them: a vehicle 2 to 5 KB, a landscape up to 9. Round things are `dots()`, not circles. Repeated things are one step `win`.

## Likely to change soon

- March 2027: the Floridian is to become the Silver Star and the Capitol Limited again. Both have lines already, with Viewliner cars; check them.
- Airo runs only as Amtrak Cascades so far, next to older trains.
- VIA's Corridor: the last older cars (LRC) are on their way out; `Via *` shows the new trains.
- The first Acela still runs a few trips; it has no drawing.
