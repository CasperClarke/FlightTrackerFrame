# Ports

Read [the start page](README.md) first. Formats: the port lines in LIVERIES.md, and the tops of `ship_berths.py` and `ship_tracks.py` in `tools/liveries/`.

A port has up to six parts. Each may be missing: then a ship nobody hears lies at the port's place, comes in straight, or shows open water behind it.

## 1. The port itself

A line in `ship_ports.py`: `CODE|Name|lat|lon|OTHER,SPELLINGS`. The place is the cruise pier. The spellings are what crews really send as their destination. `python tools/look/missing.py ships` ends with codes that lead to no port; one crew's typing mistake isn't worth a line, real codes and names are.

## 2. Berths

`ship_berths.py`: `CODE|terminal|lines, most usual first|lat,lon,course|m`. `*` is any line. The place is the **middle** of the ship, the course is where the bow points. `m` if measured from a ship that lay there: its reported place, moved from the antenna to the middle with its `to_bow` and `to_stern`. Else lay it along the quay on OpenStreetMap or an aerial photo. Neighbors have to be a ship's length apart, about 330 m, and no berth lies on land. Which line uses which terminal: the port's own pages.

## 3. The way in

`ship_tracks.py`, `TRACKS`: from the open sea to beside the berth. Leaving is the same the other way round. Follow the dredged channel, and give every bend a point. For a berth in a slip the last points lie on the slip's axis.

## 4. Turning basins

`BASINS` in `ship_tracks.py`: `CODE|terminals|lat,lon`, terminals with commas between them or nothing for all, the middle of the widest water near the berths. A ship of 345 m has to fit in all round with room to spare. The first one at Miami clipped the pier, and it was seen at once.

## 5. Anchorages

A port with boats instead of a pier: a row in `ship_berths.py` that ends in `a`, with the course -1, and a track to it. Apps use them from version 1.14.0 on.

**Check every berth, track and basin on an aerial photo** (USGS for the USA): the whole hull, 345 by 42 m, stays clear of land, jetties and other piers, and passes islands on the right side.

## 6. What stands behind it

A function in `ship_shores.py`, entered under the port's code in `SHORES`, `SHORES_US` or `SHORES_CARIB` at the end of the file. One simple thing people know the place by, not a whole city: a bridge, a fort, a lighthouse, the water slides. The picture is 1000 wide and 330 high. Quay and ship hide the lowest 110 or so, so it has to reach above that. Helpers: `isle`, `land`, `sand`, `houses`, `block`, `palms`, `umbrella`, `hut`, `lighthouse`, `fort`, `tube_`, `falls`, `dome2`. A thin cross on a mast looks like a church.

```
bash tools/look/look.sh build
bash tools/look/look.sh port /tmp/p.png USMIA "USMIA=Icon of the Seas" night:USMIA
```

## 7. The sea chart

Between ports ships take the shortest way over water on a chart with squares of a quarter of a degree, `assets/sea.bin`. Where it is wrong, such as a strait that is closed, add a line to `FIXES` in `tables.py`: north, south, west and east edge, and `water` or `land`. Used from version 1.14.0 on. The way into a port is never the chart's job, that is its track.
