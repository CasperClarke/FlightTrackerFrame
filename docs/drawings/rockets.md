# Rockets, pads, spacecraft and landings

Read [the start page](README.md) first. Formats: tops of `rockets.py`, `rocketart.py`, `spacecraft.py`, `places.py` and `tables.py` in `tools/liveries/`.

## 1. What to look for

1. `python tools/look/missing.py rockets 45`. `MISSING` needs a drawing, now. `ok` only says that a name fits, and the longest one that fits counts: look whether a new variant is taken for an older one. A Minotaur IV was once drawn as a Minotaur I. It also names launch sites without a line, and the spacecraft that fly.
2. News: first flights, new paint, new or rebuilt pads and arms, landing ships, capsules, stations.
3. Rockets that were drawn from their makers' pictures, once they have flown: Neutron, Terran R, Nova, Long March 10 (its times are guesses).

## 2. Photos

- **Launch Library** has a photo of nearly every rocket, ship and station: `https://ll.thespacedevs.com/2.3.0/launcher_configurations/?mode=detailed&search=Vega`, field `image`. 15 questions an hour are allowed, so keep the answers.
- **NASA:** `https://images-api.nasa.gov/search?media_type=image&q=...`, best for American rockets, capsules, cargo ships and the Space Station.
- Launch videos, for how a pad moves.

## 3. A rocket

1. **A line in `ROCKETS`,** in real meters: stages, colors, top, boosters, fuel, times, flags, pad. The name is the launch list's. That is enough for a shaded tube with seams and engines.
2. **An entry in `LOOKS`** of `rocketart.py`: what makes it this rocket. y counts up from the foot of each part and is negative.
   - `bells=(how many seen, width, length)`, `bell=(w, l)` for the second stage, `sharp=` from .1 (pointed) to .6 (blunt), `bsharp=` the same for boosters, `color=`, `like='other rocket'`, `own=('first',)` when a stage isn't a plain tube.
   - Pieces: `band`, `rings`, `seams`, `lattice`, `fins`, `ticks`, `checked`, `soot`, `pipe`, `stack` (upright letters above each other), `word` (lying down), `signs` (Chinese; new ones go into `ABC` as strokes), flags, `mark`.
3. Work from the foot up, as on the photo: hull color, bands, gaps between stages, fins, lettering, flag, nose. Measure heights as a share of the whole rocket.
4. Of four boosters two stand in front of the first stage. Lettering has to be above them.

**Its flame** goes by the fuel letter; the colors are in `FLAMES` of `tables.py`, and a new letter can be added there. **Its legs:** a drawing `<rocket> leg` in `places.py`, folded, and a line in `LEGS` of `tables.py` saying where it turns, in meters out and up from the middle of the foot, and how far it opens. **Its fins on the way down:** `<rocket> fins`. **What it stands on:** `<rocket> mount`. Without these the app draws plain ones.

## 4. Pads and what moves

The last field of a rocket's line is its pad: `strongback`, `catch`, `arms`, `tulip` or `none`, with numbers for when, how far and how fast. Anything more goes into `PIECES`: a shape, a color, the point it turns around, and how far it goes from which second to which. Look at the pad's own photos for the side the tower stands on, and at videos for what swings when. A tower on the left with an arm that swings down 70 degrees, for a rocket whose pad is `none+example`:

```python
PIECES = [
    'example|b|8a9098|M-8 0H-6V-40H-8Z|-7,0|',
    'example|b|c0524a|M-6 -30H-1.6V-28.5H-6Z|-6,-29|-70,0,0,-1,4',
]
```

`look.sh liftoff` draws the seconds around liftoff.

## 5. Capsules, cargo ships, stations

In `SHIPS` of `spacecraft.py`, real meters, the middle of the foot at 0,0:

| Name | What |
|---|---|
| `X` | the capsule alone, as it comes home |
| `X up` | flying, solar cells spread |
| `X load` | folded, as under a nose cone |
| `X chutes` | its parachutes; also says that it carries a crew |
| `X launch` | on its rocket, only for Starliner and Orion |
| `25544` | a station, by its number in the orbit list |

`X` is how its missions and its entry in the orbit list begin. A new spacecraft or station needs nothing but its drawings. Use `fade()` for round hulls: dark, light, middle, dark. A path that a helper moves may only use absolute `M L H V C A Z`. A crew's way home is a line in `CREWS` of `tables.py`, and the words for where they land in `PLACES` there.

## 6. Landing places

`places.py` has the drone ship, the landing pad, the tower that catches Starship's booster with its two arms, and Santa's sleigh. A ship or pad that looks different gets a drawing under its own name in Launch Library, such as `Jacklyn`, and `Jacklyn lamps` for the night. The tower's measures are `CATCH` in `tables.py`.

## 7. Launch sites and orbits

`SITES` in `tables.py`: the site's number in Launch Library, how the card calls it, and the usual tilt of orbits from there. Sites without a line still work, with the list's own name and a rough guess of the direction. `TILTS` and `STARLINK` give the tilt by the mission's name.

## 8. Look

```
bash tools/look/look.sh build
bash tools/look/look.sh rocket /tmp/r.png "Vulcan VC4S" "*Falcon 9"
bash tools/look/look.sh liftoff /tmp/l.png "Vulcan VC4S"
bash tools/look/look.sh landing /tmp/d.png "Falcon 9" ship "Landing Zone 4" tower
bash tools/look/look.sh craft /tmp/c.png "Shenzhou up" 48274 "drone ship"
```

Usual mistakes: letters hidden by boosters or wider than the stage, bands at the wrong height, a nose too round, a hull too white, things that float beside the hull. Then draw all rockets that share a helper you changed; they must look as before.

## 9. What was corrected before

- The first Crew Dragon was a plain cone. It needed the real hull shape, its windows, the trunk that is half black, and fins.
- Plain white tubes were not good enough, for American rockets as well as foreign ones. The level of detail now in the file is the one to keep.
- How stages turn and burn follows the flight. That is app code, not the drawing.
