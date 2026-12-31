# Cruise ships

Read [the start page](README.md) first. Formats: top of `tools/liveries/ships.py` and LIVERIES.md. Where ships tie up and what stands behind them: [ports.md](ports.md).

## 1. What to look for

1. `python tools/look/missing.py ships`: ships heard around North America without a drawing, longest first. Skip ferries. A ship seen in two months in a row matters more than one passing by.
2. News: ships that start within two months, refits, new funnels or hull art, ships sold or renamed. The IMO number stays, MMSI and name change. Take out a ship that was scrapped.

## 2. Photos

Straight side views; an image search for "<ship> side view <year>", or Wikimedia Commons. A photo from the bow makes the front longer. A second ship can stand behind the first. Refits change funnels, slides and paint, so look at the date. Not CruiseMapper, whose terms forbid collecting.

## 3. Draw

Every ship is 1000 units long, bow left, heights up from the water. Measure in thousandths of the length: the hull at bow and middle, first and last deck, where the boats hang, the funnel, the slope of the front, the steps of the stern.

1. **A sister of a known class:** one entry in `ship_fleet.py`, `MMSI Name_with_underscores class year`, entries divided by `|`. The name goes without the line's own words, which the loop for that line in `fleet()` adds. A new line needs its own list and loop. Check that `https://ais.openwaters.io/v1/vessels?mmsi=...` answers with that name.
2. **What she has different** goes into her own paint, or becomes a switch of the class.
3. **A new class:** copy the nearest one, a function for the side and one for above, and give it an entry in `CLASSES` with real length and width. A name used twice silently replaces the first. Files: `ship_carnival`, `ship_royal`, `ship_msc`, `ship_ncl`, `ship_lines` (Celebrity, Princess, Holland America), `ship_more` (Disney, Margaritaville), `ship_fine` (Cunard, Viking, Oceania, Azamara, Regent), `ship_lux` (Explora, Ritz-Carlton, Four Seasons, Silversea, Seabourn, Crystal, newer Regent), `ship_euro` (AIDA, Mein Schiff, P&O, Costa), `ship_small` (Windstar, Star Clippers, Club Med, Ponant, Emerald, SeaDream, American Cruise Lines, Viking's river and expedition ships, Silver Spirit and Shadow, Seven Seas Prestige), `ship_rest` (Disney Adventure, Mein Schiff Relax, P&O's Aurora, Arcadia, Azura and Ventura, Costa Diadema, Seven Seas Navigator, Hapag-Lloyd, Seabourn Venture, Silversea's and Celebrity's ships for the ice and Galapagos) and whatever came since. Sails: `jib` is a three cornered one, `square` hangs between two yards. Masts are higher than 230 in truth: press only the masts and sails, not the hull. Pieces are in `ship_kit.py`: `hull`, `tiers`, `decks`, `recess`, `bridge`, `house`, `mast`, `dome`, `tower`, `pipes`, `slidetower`; from above `base()`, `lido()`, `stack()`, `aftpool()`. Heights up to 230 fit; small yachts are taller for their length, `tall(steps, .77)` presses them down.
4. **Names and signs** with `fit()`, which finds the size for the room there is.

## 4. Go through this for every ship

- [ ] Slides, domes, masts, rails and courts stand on a deck.
- [ ] Windows are visible, also at bow and stern on painted or dark hulls: `bowports()`, `fronts()`. This went wrong twice.
- [ ] Names and signs are whole, inside the hull, and not on windows or doors.
- [ ] Each animal or figure appears once, where the photo has it.
- [ ] The funnel is this ship's own, as it looks today.
- [ ] Sisters differ where they really do.
- [ ] No old paint beside the new.
- [ ] Compared with another photo after drawing.
- [ ] `git diff assets/liveries.txt` shows no other ship changed.

## 5. Look

```
bash tools/look/look.sh build
bash tools/look/look.sh ship /tmp/s.png "Icon of the Seas" "Queen Mary 2"
bash tools/look/look.sh port /tmp/p.png "USMIA=Icon of the Seas"
```

A new class costs about 20 KB of the file, a sister 1 to 3. The whole file has to stay under 6 MB while frames with version 1.10.0 or older are around.

From above a ship keeps its own length to width at every zoom, so the width in `CLASSES` and the drawing have to agree.

## 6. Small boats

Off ports without a pier ships lie at anchor. The boat that takes people ashore and the pontoon it leaves from are in `ship_boats.py`, written like classes of ships and found by the app by their names, `tender` and `pontoon`. The app moves them and turns them round.
