# Subway cars

The moving picture on the card of a subway train or streetcar: its own cars in their paint, in a tunnel while it is under way, and at a tiled station with the station's name while it stands. Or in the open, with the city's own land behind it. So far for Boston, Denver and Pittsburgh. Read [README.md](README.md) first, above all its rules for photos.

## How it is built up

Everything is made in `tools/liveries/metros.py` and ends up in the livery file, so **new cars, paint, number ranges and backgrounds reach the frames in a night, without a new version of the app**. The format is at the top of the script. Four kinds of lines, all with a small m:

| Line | What | In `metros.py` |
|---|---|---|
| `mV` | one car in its paint, its length, and what the card says of it | `V`, and one function for each |
| `mF` | which car numbers are of which kind, on which line | `FLEETS` |
| `mD` | what a line usually runs, and what is behind its trains | `USUAL` |
| `mB` | a background: a far and a near picture, and where the station's name goes | `BACK` |

**What a frame does with them:** it draws every car and background, small, before it takes a file, and keeps the old file if one can't be drawn, if a table names something that isn't there, or if more than a fifth of these lines is gone. A file without a single one is taken, and then the cars that came with the app are used: it was made before there were any. An open card changes to the new cars by itself.

**Only with a new version of the app:** another city (its lines, stations and live data), how the picture moves, and where a line is in the open. Versions that don't know the subway skip these lines.

## Which cars a train gets

1. **The number of each car, if the live data has it.** The MBTA names every car of a train (`carriages`, each with a `label`), the front one first. `FLEETS` says what a number is: 1938 on the Red Line is a CRRC car. The number is painted on the car too. Trains of mixed cars come out right, as do two types of streetcar coupled together.
2. **Otherwise what the line usually runs**, from `USUAL`: how many cars, and the most common kind. The card then says "Usually: ...", and no number is painted. The same goes for a single car whose number is in no range.

So every line needs a row in `USUAL`, and a wrong or missing number never leaves a hole. A route without a row, as the commuter trains, keeps the card without a picture.

`line` in both tables is what the route's id begins with. `Green` fits `Green-B` to `Green-E`. In front of the lines of Denver and Pittsburgh stands `den:` and `pit:`, as in `Transit.java`. The first row that fits wins.

**Most common means most cars in service now**, not most ever built. Count them in the live data on a working day:

```bash
curl -s --compressed 'https://api-v3.mbta.com/vehicles?filter%5Broute_type%5D=0,1&fields%5Bvehicle%5D=carriages' | python3 -c "
import json, sys, collections
n = collections.Counter((v['relationships']['route']['data']['id'], c['label'][:2]) for v in json.load(sys.stdin)['data'] for c in v['attributes']['carriages'] or [])
for k, many in sorted(n.items()): print(*k, many)"
```

One question is enough; the service allows 20 a minute without a key.

Counted on January 1, 2027, a holiday at noon: Red 48 `red3`, 40 `red4`, 4 `red2`, 2 `red1`; Orange and Blue have one kind each; Green 40 `type8`, 36 `type7`, 4 `type9`. On the Green Line that is as good as even, and `type7` was taken because more of them were built for it and still run. Count again on a working day.

## The cars of Boston

| Kind | Numbers | Built by | Length | To tell it by |
|---|---|---|---|---|
| `red1` | Red 1500-1699 | Pullman, 1969-70 | 21.2 m | white above, red below, 3 doors, few wide windows |
| `red2` | Red 1700-1799 | UTDC, 1987-89 | 21.2 m | the same paint, more and narrower windows |
| `red3` | Red 1800-1899 | Bombardier, 1993-94 | 21.2 m | bare steel, one red band, 4 doors |
| `red4` | Red 1900-2199 | CRRC, since 2019 | 21.3 m | silver, red below and up around a black face, 4 doors |
| `orange` | Orange 1400-1599 | CRRC, since 2018 | 19.8 m | as `red4` in orange, 3 doors |
| `blue` | Blue 0700-0799 | Siemens, 2007-09 | 14.9 m | steel, blue band, 2 doors, an arm on the roof for the wire |
| `type7` | Green 3600-3799 | Kinki Sharyo | 22.0 m | white above, dark green below, one joint, high floor |
| `type8` | Green 3800-3899 | Breda | 22.6 m | gray with teal, sloping front, two joints, low middle |
| `type9` | Green 3900-3999 | CAF | 22.6 m | green band at the windows, black face, two joints |
| `pcc` | Mattapan 3000-3299 | Pullman, 1945-46 | 14.0 m | orange and cream, round |

## The cars of Denver and Pittsburgh

| Kind | Numbers | Built by | Length | To tell it by |
|---|---|---|---|---|
| `rtd` | `den:10...`, no numbers in the data | Siemens SD-160, since 2006 | 24.8 m | white, a blue, red and orange band below the windows, a blue field at the cab, one joint, high floor |
| `emu` | `den:`, no numbers in the data | Hyundai Rotem Silverliner V, 2016 | 25.9 m | bare steel, a blue band with a thin red line, two doors, a long box on the roof |
| `sd400` | Pittsburgh 4201-4255 | Siemens, 1985-87, rebuilt by CAF | 25.8 m | light gray, a dark band at the roof, gray checks along the side, one joint |
| `caf` | Pittsburgh 4301-4328 | CAF, 2003-04 | 25.8 m | the same shape, whiter |
| `cafnew` | Pittsburgh 4312 | | | the paint of 2026: slate blue with yellow arcs. More will get it: look for photos, and add their numbers |

Denver's older SD-100 cars look nearly the same and aren't told apart. How many cars a train has isn't in the data of either city: two are drawn for Denver, one for Pittsburgh.

Left out on purpose: the letters of RTD and PRT, whose licenses don't give their marks, and the T in its circle, which most of these carry. The license for the MBTA's data doesn't give its marks. Lengths are published figures; paint was drawn from photos on Wikimedia Commons, which were only looked at.

## A new car or paint, step by step

1. **Look at photos**, three or more: the whole side, the front at an angle, and one of the last two years. Write down: the length, how many doors and where, where the color begins and ends (at the floor, below the windows, at the roof), the front's slope, what is on the roof, where the number is.
2. **Copy the nearest function** in `metros.py` and change it. Then it needs a row in `V`, and one in `FLEETS` with its numbers.
3. **Work from the large to the small.** First the outline and the length, then the colors, then doors, then windows between the doors, then front, lights and number. Doors and windows are what a kind is recognized by at this size: count them.
4. **Write:** `python tools/liveries/metros.py` says at once if a table names a car or a background that doesn't exist. Then `bash tools/look/look.sh build` puts it into the livery file.
5. **Look**, in the tunnel and at a station:
   ```bash
   bash tools/look/look.sh metro OUT.png "t Red - red4=1938 red4.r=1939" "s Red Harvard red3=1857 red3.r=1856"
   ```
   That is a background's letter, the line, the station with `_` for spaces or `-`, and the cars with their numbers.
6. **Test:** `bash tools/look/look.sh check`: no line may say `WRONG`. Then `tools/checks/run.sh BostonChecks`, with the new numbers in the list in `BostonChecks.cars`.
7. **Publish** as [LIVERIES.md](../../LIVERIES.md#publishing) says, with an owner's OK.

### Measures

- 40 units are one meter, the front is on the left, x from 0 to the length. Heights go up from the top of the rail.
- A usual car: wheels from 0, body from 40, floor and doors from 42, windows from 90 to 125, roof at 148. A low streetcar: body from 26, low doors from 22, roof at 146.
- Nothing above 200: the picture of a car ends there. Nothing below 0.
- The length goes from coupler to coupler, so cars put end to end fit.

### The pieces

| Piece | For |
|---|---|
| `frame(L, base, top, art, ...)` | a whole car with body, wheels, boxes below and couplers. `art` is painted on the body and cut off at its outline. `nose` gives it a sloping front |
| `doors(x, w, lo, hi, c)` | a pair of leaves with windows; x is the middle |
| `pane(x, w, lo, hi)` | one window in its rubber |
| `number(x, up, size, c, before)` | the car's own number; `before` is `'0'` where a zero is painted in front of it |
| `truck`, `under`, `bellows`, `arm` | wheels, boxes below the floor, a joint, a raised arm |
| `both(L, steps)` | draws the left end again at the right one, for cars with a cab at either end |
| `painted`, `crrc` | whole families, where only color, doors and windows differ |

From `ships.py` and `trains.py`: `R` a rectangle, `P` a shape, `S` a line, `G` and `RG` the same with shading, `dots` for anything round, `win` for something repeated, `clip` to stay inside an outline.

### Words that the app fills in

| In the drawing | Becomes |
|---|---|
| `####` | the number of this car, or nothing |
| `#WIN` | the color of windows: lit below ground and at night, dark by day |
| `#LINE` | the color of the line, as in `assets/boston.txt` |

Use `#WIN` for every window where people sit, and `GLASS` for the driver's, which is dark.

### Cars that look back

Subway cars come in pairs, each with one cab. Cars in `TURNS` get a second line, `name.r`, made by `back()`, which keeps the lettering readable. In the train every second one looks back. Streetcars that have a cab at either end, or that turn in a loop, aren't in `TURNS`.

## Backgrounds

1000 wide and 330 high, the rail is 300 down. Both pictures have to go on at the right edge where they begin at the left one, as they are put side by side without end: repeat things every 125, 250 or 500, and keep single things away from the edges.

| Letter | What | Used |
|---|---|---|
| `t` | a tube of iron rings, with cables, lamps and a walkway | under way |
| `s` | tiles with a band in the line's color and the station's name, posters, people, pillars | while it stands |
| `o` | woods, from `landscapes.py` | the Mattapan Line, which is never below ground |
| `d`, `e` | Denver, with the mountains far behind; the same at a platform | Denver |
| `h`, `i` | Pittsburgh, houses on a wooded slope; the same at a platform | Pittsburgh, but for its stations below ground, which have `t` and `s` |

- **The far one goes by more slowly** than the near one, by `share`: 0.8 for a wall just behind the train, 0.08 for hills.
- **What makes a tunnel round** is light and the height of the plates: bright and high straight ahead, dark and low toward the roof and the track. A wall with even stripes looks flat.
- **The upper 90 pixels can be cut off** when the card needs room. Nothing that matters goes above 200.
- **The train covers** the wall from the floor to 150. Names and posters belong above.
- `signs` says where the station's name goes: its middle, how far up, and how wide it may be. Long names are written smaller.
- The last field is 1 for a place in the open. Its sky is empty: the app paints it, with the time of day.

## Another city

It needs live data that is free, without a key and allowed: read the license, not only the page about it. Then:

1. **Lines and stations:** a row in `CITIES` of `tools/make_city.py`, and `python tools/make_city.py NAME` makes `assets/NAME.txt` from the city's timetable (GTFS). Look at the names, and at a picture of the lines.
2. **Live data:** a row in `Transit.ALL`. If it is GTFS-realtime, `Gtfs.java` reads it. See first which of these it says: the next station, the direction, whether a train stands, the number of its cars.
3. **Cars and backgrounds** in `metros.py`, with the city in front of its lines. Without car numbers in the data, `USUAL` alone is enough. Where the file says which stations are below ground (`u`), a row in `USUAL` has two more backgrounds for there.
4. **The last station with a time isn't where a train goes**, as times are told for an hour ahead. So the file lists where each line's trains really end.
5. `CitiesChecks`, [limits.md](../limits.md), the README's sources, and the text of the switch in the settings.

**Looked at on January 1, 2027, and left out:** cities whose data needs a key, as it would have to be in this public repository, or a server.

## What it can't do yet

- **In Boston it doesn't know where a line comes to the surface.** Long parts of the Red, Orange, Blue and Green Lines are in the open, and the picture still shows the tunnel there, and tiles at every station.
- The speed is rarely in the data. Without it the picture moves at the usual speed of the line.
- Which side the doors open on, and the real look of each station, are left out.

## Likely to change soon

- **Green Line Type 10**, 114 feet long with numbers from 4000, is expected from 2027. Until it is drawn, such a car is shown as what the line usually runs.
- **The Red Line gets new cars all the time**, and the old ones go: count again every half year, and change `USUAL` when `red4` is the most common. Then `red1` and `red2` can go too.
