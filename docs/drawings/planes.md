# Planes

Read [the start page](README.md) first. Formats: tops of `tools/liveries/above.py` and `gear.py`, and LIVERIES.md.

## 1. What to look for

1. **Types without a drawing:** `python tools/look/missing.py planes`. At the end of 2026 it was 0.1 to 0.4% of the planes in the air. If a number gets worse, find out why first. Home-built and rare types can share the shape of the nearest one: add the code to `RULES`.
2. **Busy operators without a paint,** in the same list. Flight schools and one-off owners aren't worth it.
3. **New, changed and retired liveries:**
   - `planespotters.net/photo/news/archive/YYYY/MM`: special liveries by month, with tail numbers. The best source.
   - `planescope.app/special-liveries`: current ones by airline.
   - Web search for "<airline> new livery <month year>", US airlines first.
   - Special liveries end too. If photos of the last months show normal paint, take the tail number out.

**Which paint an aircraft gets:** the one its tail number really wears, else its airline's, else its maker's house colors. A private aircraft's own paint is only for its own tail number. Drawings have no tail number of their own; the app puts the right one on.

## 2. Photos

An image search for tail number and livery, NASA's image library for NASA's planes. Check the tail number in the photo. airport-data.com, JetPhotos and jetpics.com don't allow programs.

## 3. Which file

| What | Where in `tools/liveries/` |
|---|---|
| An airline's standard paint | `airlines.py`, `air(code, iata, name, text, body, fin, eng, wl)`; the code is the one callsigns begin with |
| Whose paint SkyWest's and Republic's planes wear, by tail number | `regional.py` |
| Frontier's animals, by tail number | `frontier.py` |
| A special livery for certain tails | `special.py`, `paint(code, name, tails, like, **k)`, before the outsize freighters |
| Private: makers' colors, fleets, one owner | `houses.py`: `MAKERS`, `FLEETS`, `TAILS` |
| An owner's name in the registry to a paint | `NAMES` in `../make_liveries.py` |
| Shapes of airliners | `shapes.py` |
| Everything smaller, helicopters, airships | `private.py`, `Draw(long, tall, before)` in meters |
| Type code to shape | `RULES` in `../make_liveries.py`; the first that fits counts, so new ones go to the front |
| From above | `above.py`: `plane()`, `like()`, `heli()` |
| Wheels, lights, blades | `gear.py`: `GEAR` or `FIXED`, `AIRBUS` or `LIGHT`, `LAMPS`, `BLADES` |

## 4. Paint

Steps are lists `[frame, path, color(, line width)]`, drawn in order. The frames:

- `b` the hull: 0 to 1 from nose to tail and from roof to belly, y down. It is long and flat, so circles and strokes come out squashed: use `_ov()`, `_b()` or `stars()`.
- `f` along the slanted fin: y is 0 at the foot and 1 at the tip, **up**. For bands and flags.
- `c` on the fin but upright, its middle at 0,0, y **down**. For logos: `disc`, `ring`, `star`, `petals`, `bird`, `leaf`, `cross`, `heart`, `letters()`.
- `r` the rear hull, in hull heights from the back of the fin's foot, x negative toward the nose. For anything that has to keep its proportions.

`letters(text, color, size, x, y, frame, slant, bold)`: x is the middle, y the feet. `star()` is for frame `c`; for another take its path, `star(...)[0][1]`. `reg=[color, 'fin']` puts the tail number on the fin.

Colors from above are read off the side view. Where that is wrong, give `top={'hull': [...], 'fin':, 'eng':, 'wing':, 'tip':}`; the hull is one color or ten from nose to tail.

Traps:
- A paint named in `TAILS` of `houses.py` loses its callsign line.
- A bare company word also matches other people. "goodyear" once painted a tire company's jets as blimps, and "star air" is two airlines. Use the full name.
- Private shapes take an owner's paint only from `FLEETS`, and then every private plane of that owner wears it.

## 5. A new shape has five parts

1. **Side view,** nose left, from a side drawing or an exact side photo plus published length and height. Outline first: nose, windshield, belly line, fin. Then windows and doors, in the right number and place.
2. **Its type codes** in `RULES`; also in the set of types below it when `assets/aircraft.json` doesn't know the code, else nothing happens. Then a line in `above.py`, also for a type that shares another's side view.
3. **From above:** published length, span and hull width. It only has to be roughly right, but a 747 has four engines and is much bigger than a Cessna.
4. **Wheels** where they really stand. Airliners: the FAA's Aircraft Characteristics Database. Corporate jets: measure a published side drawing as a share of the length. The database's wheelbase alone once put them too far back.
5. **Lights and propellers:** wing tip, tail, beacon, landing light, taxi light, and the blades when there aren't three. Look at the map's lights too. The map hangs red and green on the wing tips of the shape from above, white on the end of the tail, the beacon at 45% of the length. A craft without wings needs a trick, as `SHIP` at the end of `above.py`: on the blimps the lights were once far too far forward.

`make_liveries.py` prints every shape or type that lacks a part. That list must not grow; `BALL`, a balloon, is on it on purpose. A shape belongs to a type code, so two kinds with one code share it. Only paint can go by tail number.

## 6. What was corrected before

- **Gulfstreams:** G1 to G800 each have a shape of their own. People who fly them see every mistake: wheels, windows, engine place.
- **747s:** the hump and the length took many rounds and are now right. Leave these shapes alone. The same goes for the Dreamlifter.
- **N565AB,** a G280: its paint is only for that tail number. Other G280s wear the maker's.
- **737-800 and A220** once looked alike. Check nose, tail cone and engines of a new airliner against its rivals.
- **American:** the stripes on the fin have to be the right flag.

## 7. Look

```
bash tools/look/look.sh build
bash tools/look/look.sh plane /tmp/side.png b738:SWA g280:N565AB:N565AB
bash tools/look/look.sh above /tmp/top.png B738:SWA C172:CESS
```

Compare outline, line of windows, lettering (spelling, place, size, nothing cut off), logo on the fin, colors of engines and winglets, wheels on the ground, lights on the plane.

## 8. Known gaps, December 2026

- Without a drawing: BTB2, B26, Q9, SLH4, KR34, PETR, VR7 and a few home-built ones, all rare.
- SkyWest's and Republic's callsigns don't say for whom they fly, so their tail numbers are listed in `regional.py`. New planes and changed contracts have to be added there. Those not listed stay plain until tapped.
- 13 to 19% of private planes wear their operator's paint, the rest their maker's colors.
- `GA4C` for the new G400 is a guess. `E550` is also the Praetor 600.
