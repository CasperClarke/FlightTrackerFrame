# Ports

Read [the start page](README.md) first. Formats: the port lines in LIVERIES.md, and the tops of `ship_berths.py` and `ship_tracks.py` in `tools/liveries/`.

A port has up to six parts, and maybe a calendar (part 8). Each may be missing: then a ship nobody hears lies at the port's place, comes in straight, or shows open water behind it.

All 309 ports have berths or an anchorage and ways in since December 2026, and a turning basin where there is room. 15 in the USA were measured and made by hand. The others were worked out from a map by `tools/ports/`, looked at one by one, and corrected where a real ship was seen lying elsewhere. Nobody expects them to be exact, but they must look right. Parts 2 to 5 say what is wanted, "Making them with the tools" how to do it.

## 1. The port itself

A line in `ship_ports.py`: `CODE|Name|lat|lon|OTHER,SPELLINGS`. The place is the cruise pier. The spellings are what crews really send as their destination. `python tools/look/missing.py ships` ends with codes that lead to no port; one crew's typing mistake isn't worth a line, real codes and names are.

## 2. Berths

`ship_berths.py`: `CODE|terminal|lines, most usual first|lat,lon,course|m`. `*` is any line. The place is the **middle** of the ship, the course is where the bow points. `m` if measured from a ship that lay there: its reported place, moved from the antenna to the middle with its `to_bow` and `to_stern`. Else lay it along the quay on OpenStreetMap or an aerial photo. Two berths at one pier need a ship's length, about 330 m, or the pier's width between them, and no berth lies on land. The app fills a port's berths from the top, so the most usual one comes first.

**Every cruise pier counts, not only the best known one.** Saint Thomas has Havensight and Crown Bay, Cozumel has three, and other islands have two. Which line uses which: the port's own pages, and ships seen there. A second pier may be up to 9 km from the port's place; the app takes a ship within 14 km as being in port.

## 3. The way in

`ship_tracks.py`, `TRACKS`: from the open sea, more than 5 km out, to beside the berth. Leaving is the same the other way round. Follow the dredged channel, and give every bend a point. For a berth in a slip the way ends off the slip's mouth, in line with the berth.

## 4. Turning basins

`BASINS` in `ship_tracks.py`: `CODE|terminals|lat,lon`, terminals with commas between them or nothing for all, the middle of the widest water near the berths. A ship of 345 m has to fit in all round with 30 m to spare. The first one at Miami clipped the pier, and it was seen at once. A port without such water gets none: its ships leave the way they came.

## Speeds in and out

`ship_paces.py`: how fast ships leave and come in, by the distance from the berth, and how long they take to turn. They belong to the way: **whoever adds or changes a way checks the speeds as well.** The lines for `*` count for every port; a port, or some of its terminals, can have its own: `CODE|terminals|away, open, home or turn|km,knots km,knots ...`. The file's top explains them.

In the livery file they are lines `Q pace`, tab, where, tab, what, tab, values. Where is `*`, a code, or a code and the middle of a berth: `USMIA 25.77926,-80.17498`. Apps read them from 1.15.0 on, older ones skip them, and a line that makes no sense is left out. The app keeps the usual ones for a file without.

`python tools/ports/tempo.py FOLDER` measures them from two weeks of real tracks (Open Waters, no key, about an hour, at most 12 questions a minute; never beside another program that asks there). It prints the speeds of all calls together and writes `MEASURED` in `ship_paces.py`: every port with 3 calls, or 2 of different ships, gets its own lines. The fewer calls, the closer they stay to the usual speeds. Keep FOLDER from month to month, so that more and more calls count; `-n` asks for nothing and only works out the lines again. Do that after every new or corrected way too, because the length of the way counts. Then build the file.

At the end it tries the speeds on calls of ships they weren't made from: "own" has to be smaller than "usual". In December 2026 that was 14 against 19 % of the time in and out, with 248 ports. Replayed in the app, ships were about 3 to 13 % closer to the real ones on the way out and up to 5 % on the way in: a small gain, because the app also goes by what a ship was last heard doing.

Ports without a receiver nearby have no such tracks and keep the usual speeds. A line in `PACES` made by hand goes before a measured one.

## What ships usually do

Many ships are heard by nobody for days, most of all in the western Caribbean. From 1.17.0 on such a ship leaves the port it was bound for after its usual stay and sails to the port it usually goes to next, for five days at most, marked as estimated. A real report always wins, then the ports' calendars, then this.

A ship last heard coming slowly toward a port right ahead of it counts as bound for that port, even when it names no destination, or one that lies elsewhere. A ship last heard lying in a port leaves it the same way, by the calendar or after its usual stay, but never from a dry dock. A frame that was off for days works all of this out when it starts.

After 1.24.0 a ship on its way in is drawn by its own speed for the first 20 minutes after each report (`Ship.lately()`), and only then, little by little, as its plan needs it. It counts as docked within 1 km of its port once it is slower than 1.5 knots: before, any speed was enough, so a ship that was still turning stood still on the map and was pulled up to 700 m to its pier with each report. One that sails out while its crew still names the port it left isn't sent back there.

A new ship, and any ship in a port where it hasn't been, does what most ships of its line do from there, then what most ships of all do. Those are the lines `Q usual` with the name of the line or `*` where the number goes.

`python tools/liveries/ship_usual.py STOPS.json` works it out from where ships really stopped in the last 100 days and writes `usual.txt` (lines `Q usual`). Renew it every month, because itineraries change with the season. The file's top explains the lines.

**When a ship leaves.** The stops come from places two hours apart, so a ship is seen lying later than it tied up and for the last time before it left. `real()` in `ship_usual.py` puts that right: 1.6 hours at the start and 1.0 at the end, typical of 1,065 arrivals and 980 departures of 2026 that were also recorded minute by minute. Stops from places with another distance in time need other numbers (`COMES`, `GOES`). Until file 2026123125 this was missing, and unheard ships left up to two and a half hours too early. From the version after 1.19.0 on the app also looks at the clock: in a port that a ship knows it leaves between its usual stay and its usual time of day. On 960 departures the typical miss fell from 2.6 hours to 1.0 when the arrival is known, in Miami, Port Everglades and Port Canaveral from 2.7 to 0.4 (23 departures).

**With days to spare.** A ship whose plan would have it creep along at under 8 knots stays out longer and comes home faster, halfway between the two. On the 320 trips below the typical error after two days fell from 141 to 120 km with a known destination, and from 116 to 94 without one.

**Old places that come again.** On 2026-12-29 at 13:06:56 UTC the position service sent day-old places of several ships as new ones. A message that carries only the ship's destination (`ShipStaticData`), from a ship that seems to come in to its port half a day or more after it wanted to be there, counts for the time it wanted to be there (`Ship.really()`).

**Pilots' boards.** For Port Canaveral and Miami the harbor pilots' public boards say which ships are in port and when they leave (`Boards.java`). A later report by the ship itself always wins; then the board, then the calendars. While the board has a ship in port it stays, also past its time; once it is gone there it leaves. A ship that a board doesn't have in the next days isn't guessed to come there.

**Cruise Port Live** (cruiseportlive.com) is free with a visible link back, which the credit line of the map has. Its feeds have today's ships in Miami, Port Everglades, Port Canaveral, Galveston, Seattle and Tampa with the times they really came and left (`Boards.java`). Only a measured time makes a ship one that is in port or gone. The pilots' boards go first, but for a measured departure: on December 31, 2026 it had Wonder of the Seas leaving Miami four minutes after it left, while the pilots' board still said "in progress".

**Plans of web sites** (`Plans.java`) fill the days that neither a calendar nor a board has, and go before habits. Best first: Cruise Port Live's page per ship (125 of our ships; it has the next cruise only, so a frame has to read it before the ship sails), CruiseTimetables.com (a page per ship and month, all lines, each ship every five nights, big lines first, two pages every few minutes, the oldest first, so that a night that is too short goes on in the next), Crew Center (crew-center.com, a page per ship with four months of ports and times, all big lines but AIDA, each ship every five nights), Schiffsradar24 (schiffsradar24.de, only AIDA and TUI, every night, because it only has the cruise that a ship is on), OnShore (www.onshoreday.com, the Caribbean's ports and the American home ports for about three weeks, read for the 81 ships that Crew Center lacks or has little of: Celebrity, Disney, Cunard, AIDA, TUI and small lines) and the Caribbean Shore Excursion Planner (14 ports). Each frame reads them once a night, one page at a time, beginning at a random minute between 1 and 2, and only while nobody uses it and no update is coming in. A site that refuses (307, 401, 403, 429, 451, 503; Crew Center's firewall) is left alone until the next night, after that for two, four and up to sixteen, over restarts too. CruiseTimetables.com is SWITCHED OFF in `Plans.on` until Zack decides: it refused a reader on December 31, 2026, after 108 pages at nine a minute, so a frame reads at most 60 a night, two every five minutes. Crew Center is SWITCHED OFF for frames too: its firewall, Sucuri, answered every one of their six requests of December 31 to January 2 with 307, probably a check for programs. Only the monthly job still reads it, for the livery file, and stops as soon as it is refused as well; nobody works around that. `adb logcat -s FlightFrame | grep plan` shows every page, its answer and the pause after it. A site that fails is left alone for an hour, then longer, up to a day. A plan never counts as a report and never moves a ship that is heard elsewhere. `Plans.on` and `Boards.on` switch off each site by itself, and `Plans.source` says which one a call is from. CruiseTimetables.com blocks Claude by name, so Claude doesn't read it, neither here nor on the desktop. The first list, `tools/liveries/timetables.txt`, was made by Zack with `tools/look/get-cruise-schedules.ps1`; it runs out at the end of January 2027. Crew Center has the same: against that list it had the same port on 97% of the ship days and every time within the hour. Its robots.txt lets every program in and it has no terms about copying, but its makers also run cruisedig.com, whose terms bar that, so that one is left alone. OnShore and Schiffsradar24 let every program in by robots.txt, and no terms about copying were found on them; on December 31, 2026 OnShore had the same port as Zack's list on all 36 days that both have and all 48 times within the hour, and the two agree with each other on all 21 days in common. Which page is whose: lines `Q page`, from `tools/liveries/pages.txt`. Barcelona's open data can't be used, its site refuses programs.

**The first file.** So that a new frame doesn't begin with nothing, lines `Q plan` have what Crew Center, OnShore, Schiffsradar24, Cruise Port Live and the Caribbean Shore Excursion Planner said when the drawings file was made, for about ten weeks. **Every month**, before `make_liveries.py`:

```
ANDROID_JAR=.../android.jar bash tools/look/plans.sh      # about twenty minutes, writes tools/liveries/plans.txt
```

It reads the pages with the app's own `Plans.java`, one every two seconds. When a site fails or has less than half of what it had, the old file stays and the tool says so. Every ship has a line, also one without a call (`-`), so that no version takes a quiet month for a broken file. A frame's own reading goes before the file.

**How long to guess.** From the version after 1.19.0 on for 14 days after the last report instead of 8. On 352 voyages from November and December 2026, without calendars and boards, the ship was in the right port in 91% of the calls after a day, 69% after three, about 30% after five to nine and 23% after ten to fourteen; half were within 450 km after eight days, 404 after ten and 769 after two weeks. Of the 134 ships that only AISHub hears, 1.19.0 would have 133 at the lost ships' party after eight days of silence.

**Schedules keep a ship from getting lost.** A call that a calendar, a board or a site's plan has for certain (not a `~` one) counts as a sign of life from 14 days before it on, so a ship whose schedule is renewed every night isn't given up after those 14 days (`Ship.known()`). When a schedule has it in a port now where it isn't thought to be, or nobody knows where it is and a call comes within 14 days, it goes there, unless its last report was less than 12 hours ago, is too far away for that, or named another port for about then (`Ship.scheduled()`).

**Ships that repeat a trip.** Most ships sail the same round trip again and again. `Been.round()` finds after how many days, 3 to 28, the calls of the last five weeks come again; when at least 0.4 of them do, the ship sails its last trip once more by the calendar (`Been.after()`), from 0.6 on at once, below that from the fifth day after its last call. Such a ship isn't given up after 14 days but after 28. On 710 voyages from autumn and winter 2026 those with 0.8 or more were in the right port in 60% of the calls after two weeks (43% before) and 48% after four (29% before).

**Schedules with days between.** When a schedule has eight or more calls in the ten days around, nothing is missing in it: then the ship goes from one call to the next without a port that it usually visits between (`Calls.then()`). A call that was over before the frame had the schedule counts too: the ship goes on from there, not from where it was last heard (`Ship.passed()`). In port by its schedule, it leaves 75 minutes after its last report once the planned time is half an hour past; without one, after four hours.

**Time to spare.** Ports are often close together and the calls a day apart. A ship that would need less than 10 knots to arrive on time (`SLOW`) gets a longer way instead of creeping along outside the harbor: `Sea.way()` with more km adds long rounds on the open sea, away from both ports and 15 km or more from land, so that it sails at about 10.5 knots (`EASY`) and still comes when it is due. One that was heard going slowly within 100 km of its port keeps its own way. Over five days from December 31, 2026, 22% of the arrivals in 1.19.0 took more than 4 hours for the last 30 miles, and 33 more than 12 hours; now 4%, and none more than 12. Of 394 real arrivals it was 5%. How far off the ships at sea are has hardly changed (35 km typically, 34 without the rounds).

## Where ships have been

`python tools/liveries/ship_been.py STOPS.json` writes `been.txt` from the same stops as `ship_usual.py`: where each ship lay in the last four months (lines `Q been`, 150 KB). For a ship that nobody hears, versions from 1.19.0 on look for the time in it that is most like now, by the ports before, the one it is bound for and the day of the week, and go on as the ship did then. Every frame adds the stops that it sees itself (`stops.txt` in its own files). What ships usually do (`Q usual`) only counts when nothing fits. Renew it every month.

Tried on 320 trips of 2026 in the app, each with only what was known by then; how far off a ship that had said where it goes was, half of the time, in km:

| Not heard for | 48 h | 72 h | 100 h |
|---|---|---|---|
| Normal trip, 1.18.0 | 78 | 142 | 297 |
| Normal trip, 1.19.0 | 42 | 44 | 78 |
| The same with stops that end three weeks before | 41 | 42 | 79 |
| It left a port out, 1.18.0 | 210 | 843 | 956 |
| It left a port out, 1.19.0 | 144 | 344 | 297 |

## Where lost ships go

From 1.19.0 on a ship that nobody has heard for three days, and that nobody can place any more, lies at a port that doesn't exist: "No man's land" at 0, 0. All lost ships have a party there until they are heard again. It is no line D but line `Q party`, so earlier versions don't know it, no ship is ever sent there, and neither the search nor the map from far away shows it. Its docks, berths, picture and name are in `tools/liveries/ship_party.py`, the lamps, balloons and confetti in `Party.java`. Sixteen ships fit at the piers and 48 at anchor around them.

At most 18 are at the party, the ones heard last (`Party.few()`). The others are on the map no more; the search still knows them and says when they were last heard. A ship with a planned call within the next 14 days doesn't go there.

## Sea lanes

Ships sail nearly the same line between two ports every time. From 1.18.0 on the app takes that line, in either direction and also from halfway, and only looks for the shortest way over the water where nobody sails. The lines are `Q way`: the ports, then the places in between.

```
python tools/ports/year.py fetch                                    # places every 2 hours over a year, slowly; never beside another program that asks there
python tools/liveries/ship_lanes.py reports REPORTS CALLS.json      # weather reports, for the holes far from land; two minutes for each 20 days
python tools/liveries/ship_lanes.py STOPS.json TRACKS REPORTS       # writes lanes.txt
```

Tried in December 2026 on every second sailing, with lanes made from the others: half of the real places were within 4 km of the lane, against 22 km for the shortest way; nine in ten within about 75 km, against 105. What is left are pairs with several ways, such as north or south of the Bahamas: there the app takes the one closest to where the ship was last heard. Once or twice a year is enough; new ports are what makes it worth it.

## 5. Anchorages

A port with boats instead of a pier: a row in `ship_berths.py` that ends in `a`, with the course -1, and a track to it. Apps use them from version 1.14.0 on. A port with piers can have them too: ships that find no free pier go there. From 1.16.0 on such ships anchor along the way in when a port has none, but a real anchorage is better.

**Dry docks and repair piers** are rows of `ship_berths.py` with the line `dock`. No ship has that line, so apps up to 1.13.0 never send one there. From 1.14.0 on a ship that can't still be at the pier where it was last heard, because another one has been heard there since, goes to a dock if the port has one: ships in dry dock switch their radio off. Freeport (three), Cadiz, Marseille, Brest, Hamburg, Palermo and Malta have them.

## Making them with the tools

`tools/ports/` needs Python with `pyarrow shapely scikit-image rasterio scipy opencv-python-headless pillow`, and what `look.sh` needs. What it fetches and works out goes to `/tmp/flightframe-ports` (or `$PORTS`). Run the steps with the codes of the ports you work on. Everything is in meters east and north of the port's place.

1. Add the port to `ship_ports.py`. If its place is good for the card but not near the pier, put a better one into `MOVE` in `lib.py`.
2. `python tools/ports/fetch.py CODE`, `extra.py CODE`, and `bathy.py` once for all: water, piers, breakwaters, reefs, depths and names from OpenStreetMap, by way of Overture Maps. No key needed. Overture deletes old releases: put the newest into `RELEASE` in `lib.py`.
3. `python tools/ports/all.py CODE` lays a hull of 300 by 34 m along every quay, wholly in water, and takes the best places; then it looks for the cheapest way from the open sea, where being near land, over a reef or in shallow water costs extra. `rev.py OUT.png CODE,CODE` draws them with their numbers.
4. **Look and choose**, one line in `fixes.txt`: `CODE|keep|add|anchor|options`. Keep: numbers from the picture, nothing for all, `-` for none. Add: `x,y,course[,length]`, which is moved to the quay, or with `!` in front stays exactly there. Anchor: `x,y`. Options, with `;` between them:
   - `start=lat,lon` and `via=lat,lon`: where to come from and pass, for fjords and the right side of an island
   - `head=x,y x,y` or `lane=x,y x,y`: points through a lock or an entrance; `head` from the sea on
   - `tail=berth:x,y x,y`: the last points of one berth's way; for a berth without a way it goes on from a neighbor's
   - `way=berth:x,y x,y`: one berth's whole way, from the sea on, for ports with harbors on two sides (St. Thomas)
   - `rn=`: meters around the berth where the fine map begins
5. `lines.txt`: which lines use which berth, `CODE|berth numbers|lines`. Without a line it is `*`.
6. `final.py CODE`, `turn.py CODE` (basins; delete `b/CODE.pkl` first to make one again), `wide.py` to look at it.
7. `ships.py` asks where big passenger ships lie now, 17 minutes for all ports. At most 20 questions a minute, and never two programs at once. `real.py` compares them with the berths. A real ship always wins over the map: put its place into `fixes.txt` with `!`.
   `sat.py OUT.png CODE,x,y,R 3` shows the place on the three clearest Sentinel-2 satellite pictures of the last two months, 10 m a pixel, without a key. **Use it for every new pier, private island and dock**: ships lying there can be measured, and it is weeks old where the map is years behind.
8. `check.py CODE`: the way, 46 m wide, and the hull at the berth, against land and piers. A few percent of the hull on the quay is the map's own error.
9. `opt.py` writes the result into `tools/liveries/` (`put.py`), builds the file, has the app sail a ship into and out of every berth both ways round (`look.sh ways`), and holds the **whole hull**, 345 by 42 m, against the map at every place (`hullway.py`). `cross.py` finds ways that go through a ship at the next berth; `tail=` leads them around. Where something touches it tries other ends of the way and other basins, and keeps the best in `chosen.json`. `opt.py -s` only writes and checks. Then compare `git diff`.
10. Speeds: `tempo.py FOLDER`, see "Speeds in and out".

**Held against real ships.** Two tools, both worth running every few months and after new ships got their drawing:
- `year.py fetch`, then `year.py`: a year of stops of all ships with a drawing, against the berths. It moves berths to where ships lay, adds and drops some, puts the most used first and gives each line the berths it really used. Read its list before `write`, and look at the ports it changes. `year.py missing` lists places ships went to that have no port yet.
- `channels.py FOLDER`, with the folder of `tempo.py`: how far real ships pass from our ways. Where they agree with each other and not with us, `write` puts their track into `fixes.txt`.

Then `final.py`, `turn.py`, `opt.py`, `cross.py`, and the speeds again, since the ways changed.

The ports in `LEAVE` in `lib.py` were made by hand and are never overwritten.

**What went wrong before:**
- A breakwater can be thinner than a square of the grid, and the way then goes right through it. The edge of the water is drawn as solid for that reason.
- A pier with a bend: the part that leads to land is only a walkway, but the tools put a ship along it (Cozumel's Puerta Maya, CocoCay). Look at a satellite picture where ships really lie.
- The nearest gap in a breakwater isn't always the ships' entrance (Barcelona, Toulon). Amsterdam lies behind a sea lock, Geiranger far up a fjord. All need a hand in `fixes.txt`.
- The numbers in `fixes.txt` count from the port's place. Whoever moves a port in `ship_ports.py` has to move them too, or keep the old place in `MOVE`.
- Never estimate a pier from memory. Celebration Key was first put 16 km from where it is, and Great Stirrup Cay's ships lay across their pier.
- A port's place can be kilometers off. If nothing is found, look at a wider map first.
- Overture's `physical` waters, such as seas and bays, run across islands. They are left out.
- Checking only the middle of a ship isn't enough. Its stern swings over a pier in a turn.
- More ships than berths: ships then lie at places that aren't in the data. Compare the calls of one day with the number of berths, and look for ships at the quay on satellite pictures. An `anchor` only where ships were really seen at anchor; Roatan's are off Coxen Hole.
- Some ships turn the long way round. Virgin's at Miami's Terminal V lie bow out, go ahead and then turn left through 260 degrees. The app takes the shorter way round in a basin, so there the way itself is drawn as the loop, wide enough that the bow follows it, and the pier has slow speeds of its own in `ship_paces.py`. Read the reported headings of a few real departures before drawing such a way: `.../vessels/NUMBER/track?from=&to=` has them.

**Known to be rough:** a ship of 345 m still touches a little on the map in tight harbors (Savona, Livorno, Brindisi, Thessaloniki, Icy Strait Point, La Reunion, Kiel and some more: `opt.py -s` lists them); such long ships hardly go there. Venice's cruise ships of today lie at Fusina and Marghera in slips narrower than that. Leith is behind a lock 34 m wide. The map lacks Le Havre's basin, so everything there counts as land, though ships do lie there. Dry docks at Genoa, Bremerhaven, Singapore and New York aren't in. Ports no ship with a drawing called at in 2026 are as good as the map.

**How good it is:** of 48 cruise ships in port on one day in December 2026, half lay within 33 m of the worked out berth, nine of ten within 143 m, before the berths were corrected with them.

**Check the ports made by hand on an aerial photo** (USGS for the USA): the whole hull stays clear of land, jetties and other piers, and passes islands on the right side.

## 6. What stands behind it

A function in `ship_shores.py`, entered under the port's code in `SHORES`, `SHORES_US` or `SHORES_CARIB` at the end of the file. Ports outside America: `ship_world.py`, the same way. Compare each with photos before it goes out. It is seen behind ships in the port, and behind those within 12 km of it that come in or have left (`Harbor.behind()`).

A port without one (277 of 463) gets a landscape of `landscapes.py`, as behind aircraft: by the kind of land nearest to it (`Lands.behind()`), hills on small islands, and hills too instead of snowy mountains and spruces within 40 degrees of the equator. Each port shows another part of it. So a port that gets a drawing in the livery file needs no new app.

A drawing is one simple thing people know the place by, not a whole city: a bridge, a fort, a lighthouse, the water slides. The picture is 1000 wide and 330 high. Quay and ship hide the lowest 110 or so, so it has to reach above that. Helpers: `isle`, `land`, `sand`, `houses`, `block`, `palms`, `umbrella`, `hut`, `lighthouse`, `fort`, `tube_`, `falls`, `dome2`. A thin cross on a mast looks like a church.

```
bash tools/look/look.sh build
bash tools/look/look.sh port /tmp/p.png USMIA "USMIA=Icon of the Seas" night:USMIA
bash tools/look/look.sh scene /tmp/s.png USMIA "NLRTM,night" "NOSVG,tied,rain"    # coming in, at night, at the quay without a drawing
```

## 7. The sea chart

Between ports ships take the shortest way over water on `assets/coast.bin`: the real coastlines of OpenStreetMap, to about a mile. It is part of the app, not of the livery file, and `tools/make_coast.py` makes it again. Where a way is wrong, such as a strait or river that is closed, add a line to `assets/lanes.txt`: a name, a tab, and places from one open end to the other. That is in the livery file as lines `Q lane` and works from version 1.15.0 on; the Panama and Suez canals are such lines. The way into a port is never the chart's job, that is its track. Version 1.14.0 has a coarse chart instead, lines `Q sea`, corrected with `FIXES` in `tables.py`.

## 8. When ships call there

A ship's card shows its next seven days, and the app uses them to tell where a ship is headed that doesn't say. Both come from the calendars that ports publish. **Every month:**

For a ship in port the card and the port's list say when it leaves (`Calls.leaving()`): by a pilots' board if that has a time, else by the schedule. Once that time is past and the ship is still there it says "Was due out", for up to 12 hours. Without a time it says that it isn't known; the app's own guess from a ship's habits is never shown as one.

Ships at sea are drawn longer than docked ones (`Harbor.large()` and `moored()`). Within 60 pixels of a berth a ship under way has the scale of the docked ones, and its own little by little up to 260 pixels (`nearing()`), or one that casts off would stand next to them several times as long. All ships of a port share one scale, the one that the tightest berths leave room for. Test: `Sizes beside`.

After a start the kept reports are old, and ships would slide for up to two minutes while new ones come in. So each ship is left out until its first answer is in and its way is worked out, those on the screen first, and then fades in at its place (`Ships.waits()`). After 25 seconds (`FIRST`) the rest are shown where they are thought to be; the first report then fades them over instead of letting them slide. Test: `Start`, in real time.

```
python tools/look/calendars.py            # some minutes; needs pdftotext, from poppler-utils
python tools/liveries/ship_rhythm.py STOPS.json      # the same file as for ship_usual.py, with new stops
python tools/liveries/ship_been.py STOPS.json        # the same again
python tools/make_liveries.py
```

The first writes `tools/liveries/calls.txt`, everything the calendars have. The second writes `rhythm.txt`: ships that have been coming to a port every week or two, for the five weeks after the last stop in the file. The third takes from both the next four months of the ships that have a drawing (`ship_calls.py`, lines `Q calls`). So the livery file has to come out at least every three months, or the days run out. Older days in it do no harm. Used from version 1.14.0 on.

| Calendar | What it covers |
|---|---|
| Virgin Islands, viport.com | Crown Bay on Saint Thomas, and Saint Croix, about 9 months, with the port before and after. Not Havensight, the bigger pier on Saint Thomas |
| Nassau, nassaucruiseport.com | about a month |
| San Juan, sanjuancruiseport.com | about 3 months; its server is slow |
| Aruba, arubaports.com | a sheet for each month |
| Alaska, claalaska.com, by the ships' agents | the whole season, with Seattle and Vancouver |
| San Diego, portofsandiego.org | the season, days without times |
| Galveston, portofgalveston.com | a year, days without times |
| San Francisco, sfport.com | a PDF for each year, with the port before and after. Its page keeps programs out, the PDF doesn't: search the web for the new year's one and put its address into `san_francisco()` |
| Cozumel, servicios.apiqroo.com.mx, by the state's port authority | all piers and the anchorage, only about ten days ahead, without the calls that were called off. The page names no terms and has no robots.txt. Any month since 2010 can be read the same way, to check what a ship did |

**Habits** fill in what no calendar has, most of all Miami, Port Canaveral, Port Everglades and, after its ten days, Cozumel. They are marked `~`, and the card says "Likely". Tried on twelve days of 2026: 95 of 100 were right in the first two weeks, 91 in the next two, 87 in the fifth, among those where the ship was heard that day. A calendar always wins, and ends a habit it contradicts. From 1.19.0 on the app also leaves a likely call out when the ship can't make it and be where it says it goes, or has just left that port. For the ports in lines `Q listed`, whose calendar has every ship, it doesn't guess a ship into the port that isn't in there.

**Two days in a row** in one port, leaving in between, is nearly always an old date that is still in the calendar: `ship_calls.py` keeps the day that fits what the ship does two weeks before or after, and says which it left out. When nothing tells them apart it is shown as one stay. Ships nobody hears have none.

A calendar that fails, or has less than half of what it had, keeps its old lines, and the tool says so. Then look at the page: a new address or a new layout is fixed in its function in `calendars.py`. Two names that mean the same go into `SHIPS` or `NEAR` in `ship_calls.py`, which drops calls that no ship could make in time and says how many.

**Another port:** take it only if the port or its agent publishes the calendar itself, robots.txt lets programs read it, and its terms don't forbid using it. Not to be used, looked at in December 2026: Port Canaveral (only with written permission), Port Everglades and Seattle's own page (keep programs out), CruisesFromUSA (its pages contradict each other), CruiseMapper, CruiseDig, CruiseSheet, CruiseDirect, and the cruise lines' own pages (they bar copying or allow personal use only). Also not to be used, looked at on December 31, 2026: bestcruiseports.com for Cozumel's Puerta Maya (robots.txt; the port authority's list has that pier too), Los Angeles, Sydney, Barcelona, Grand Cayman, Hawaii, and the sites Global Ports runs for Antigua, Saint Lucia, Barcelona, Valletta, Malaga and Las Palmas (their terms). New York, New Orleans and Boston have nothing a program can read, Miami only a report of the day. Melbourne (ports.vic.gov.au) may be used with its name under CC BY 4.0, but isn't read yet. Miami and New York are the ones most missed.

Most ships have gaps. One or two days between ports that far apart are "At sea" on the card. A longer gap, or one between ports close together, usually hides a port without a calendar, such as the home port, and says "At sea or not listed". What is heard of a ship goes before the calendar.
