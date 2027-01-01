# Roads and live traffic: is it feasible?

Looked at on January 1, 2027. A study, not a plan anybody agreed to: no Java was changed. "Checked" means a file was fetched and opened that day; everything else says so.

## In short

- **Roads: yes, everywhere.** 210 KB holds all US interstates, 22 KB the major roads around Boston. Outside the US the map tiles that the app already downloads have them.
- **Live colors: yes, but only in some places.** No free source without a key covers the United States. What works is single states, above all **California**, then **Minnesota**. Delaware and Maryland work too, but state no terms. In Europe, Flanders, France's state-run highways and Finland work.
- **Not Boston, New York or Chicago today.** Boston's feed didn't answer, New York's has stood still since December 18, Chicago's ended in 2026.
- **Smallest first version:** freeways of California with live colors, off by default, with the same code able to show plain interstates elsewhere.

![Los Angeles with speeds of 11:15 AM on January 1, 2027](roads/la.jpg)

Real speeds of 11:15 AM, a holiday: green from 50 mph, orange from 30, red below. The roads are from `tools/make_roads.py`, the photo is Sentinel-2 cloudless 2020 by EOX, traffic is from Caltrans PeMS. Drawn on a PC with the widths of the metro lines, not by the app. Each place shows the slower direction. Some colored pieces are short; the app should smooth them.

## 1. Roads

### What the map has now

`Tiles.java` reads OpenFreeMap's vector tiles for names, borders and runways only. Roads are visible only as far as the photos show them: hardly below zoom 11. But **the same tiles already contain the roads** (layer `transportation`), and the app throws them away.

### Sources

| Source | Terms | Covers | Fits? |
|---|---|---|---|
| [TIGER/Line 2025](https://www2.census.gov/geo/tiger/TIGER2025/) of the US Census Bureau: `PRIMARYROADS`, `PRISECROADS` for each state | not copyrighted, free to use in a product, but the Bureau **must be named as the source** (read in the file's own metadata) | US | **Yes**, bundled. Checked |
| OpenFreeMap tiles | [OpenStreetMap, ODbL](https://www.openstreetmap.org/copyright), credit already on the map. [Its terms](https://openfreemap.org/tos/) forbid collecting data automatically, so nothing may be harvested from it into a file; reading the tiles that the map shows anyway is what it is for | World | **Yes**, for plain roads without a file. Checked |
| OpenStreetMap extracts, bundled | ODbL: credit, and the file made from it stays under ODbL, as `coast.bin` does | World | Yes, for other countries later |
| [Natural Earth](https://www.naturalearthdata.com/about/terms-of-use/) roads 1:10m, 9 MB zipped | public domain | World | Only zoomed far out: too coarse for a city. Downloaded, not measured further |
| National Highway System, HPMS (FHWA) | not read | US | Not needed: TIGER has the same roads. Not checked |

### Measured size

Made with `tools/make_roads.py`. Both sides of a divided road become one line, and points are left out as long as the line is never farther off than the given distance.

| What | Off by at most | Lines | Points | File | Zipped |
|---|---|---|---|---|---|
| US interstates | 300 m | 2,044 | 18,652 | 136 KB | |
| US interstates | 100 m | 2,044 | 33,241 | **210 KB** | 143 KB |
| US interstates | 60 m | 2,045 | 42,872 | 252 KB | 175 KB |
| All US roads built as freeways | 100 m | 3,787 | 47,704 | 325 KB | 212 KB |
| Boston: interstates | 15 m | 20 | 458 | 2.4 KB | 1.7 KB |
| Boston: interstates, US and state highways | 15 m | 227 | 4,100 | 22 KB | 15 KB |
| Twin Cities: the same three kinds | 15 m | 126 | 2,117 | 12 KB | 8 KB |
| Los Angeles: freeways | 15 m | 71 | 1,754 | 9 KB | 6 KB |

The source is 38 MB for the country. A pixel at zoom 9 is about 100 m in the US, so 100 m is right up to about zoom 9, and 15 m up to zoom 12. The tool isn't finished: it still counts 90,000 km of interstates, where about 79,000 exist, so some second sides remain, and there are small gaps at a few junctions.

For comparison: `boston.txt` is 36 KB, `rails.bin` 1.3 MB.

### How it would be drawn

Exactly as `Subway.lines`: pieces with a box around each, what is off the screen is skipped, bends under 4 pixels are left out, `Canvas.drawLines`. `Ground.java` knows `drawLines`, not `drawPath`. The file can have the format of `boston.txt`.

| | Lines to draw for one picture |
|---|---|
| All metro and commuter lines of Boston | 1,400 at most |
| Boston, interstates and US highways, zoom 10.6 | 1,100 |
| Los Angeles, freeways in many colored pieces, zoom 9.6 | 2,700 |
| From the map tiles instead, motorways and trunk roads, zoom 9 | 3,300 (Los Angeles) to 8,200 (New York) |
| The same at zoom 7 around Boston | 9,000 |

- A dark edge below the lines, as in the pictures, doubles that.
- Every one is placed again for each drawing, on the main thread, which is the bottleneck ([lessons.md](lessons.md)). Boston's count is known to work; two to four times that is a guess **until it is measured** in the emulator and on a frame. A way out: keep the lines placed for a given zoom and only move them.
- The tiles draw both sides of each road, which is why they cost more. They would also have to be thinned on the worker that reads them.
- Painting roads into the saved map pictures would cost nothing per drawing, but then a switch or a new color needs all pictures again (up to 1.5 GB on disk). Not for traffic.
- Memory: 33,000 points are about 0.5 MB, one metro area a few dozen KB. Small against the aim of 100 MB.
- Zoomed out below about 6 the whole country needs a second, coarser set (1 to 2 km).

### With the metro lines

![Boston, above with green, orange and red, below with white, yellow and pink](roads/boston.jpg)

**Traffic in this picture is made up;** roads and metro lines are real. Above, green, orange and red: they clash. Boston has a Green, an Orange and a Red Line, and nobody can tell a jam from the Red Line. Below, flowing traffic is pale gray, slow is yellow, a jam pink: that reads, though the yellow is still near the Orange Line. Also possible: green, orange and red where no metro is shown (as in California), and roads stay plain where one is. Trains should go over roads either way.

## 2. Traffic

### Works, checked

Ages are how old the newest data was when fetched. "A day" is for a map that stands there for 24 hours.

| | California, [PeMS](https://pems.dot.ca.gov/) | Minnesota, MnDOT | Delaware, DelDOT | Maryland, [CHART](https://chart.maryland.gov/DataFeeds/GetDataFeeds) |
|---|---|---|---|---|
| Address | `pems.dot.ca.gov/feeds/D7/Data/5min/5minagg_latest.txt`, D3 to D8 and D10 to D12 | `data.dot.state.mn.us/iris_xml/stat_sample.xml.gz` | `tmc.deldot.gov/json/traveltime-combined.json` | `chartexp1.sha.maryland.gov/CHARTExportClientService/getTSSMapDataJSON.do` |
| Key | none | none | none | none |
| Terms | ["In general ... considered in the public domain"](https://pems.dot.ca.gov/), may be copied | none found; [general disclaimer](https://www.dot.state.mn.us/information/disclaimer.html): "as is" | none found | none; page says "All rights reserved", but offers it as a data feed |
| robots.txt | none (404) | none (404) | none (404) | none (404) |
| Gives | mph at each station | mph, every 30 s | mph and usual mph on each stretch | mph at each sensor |
| How many | 10,080 stations on main lanes with a speed | 1,572 stations, 1,465 of them in the Twin Cities | 630 stretches | 183 sensors with a speed; 112 of 298 were off line |
| Where it is | station number; places in `vds_config.xml` (9 MB, far too big for a frame: goes into our file) | station number; places and speed limits in `metro_config.xml.gz` (518 KB): into our file | **its own lines** | a point each, too far apart for whole roads |
| New | every 5 minutes | every 30 s | every minute or so | every 5 minutes on its page |
| Age | 9 to 14 minutes, San Francisco Bay 24 | under 1 minute | about 1 minute | most under 2 minutes |
| Size | 26 to 172 KB a district, **not zipped** even when asked | 14 KB | 155 KB zipped, 741 KB unzipped | 16 KB zipped, 124 KB unzipped |
| A day | every 5 min: 50 MB for Los Angeles alone, 103 MB with its two neighbors, as the picture above needs | every 2 min: 10 MB | every 5 min: 45 MB | every 5 min: 5 MB |

- **California's downloads are new and say so:** "PeMS is being upgraded. During the upgrade, you can download ..." Nobody promises that they stay, or stay without an account. The page's description of the columns doesn't match the files. That the fourth is the speed was checked: miles driven divided by hours driven gives the same number for 95% of stations. Whether a speed was measured or filled in couldn't be told. The server answers 304 when nothing is new, so asking again costs nothing.
- **Minnesota is the best made:** small, fresh, dense, with limits. It isn't documented for the public, only for MnDOT's own program.
- Delaware's server also has 816 detectors; the stretches are better.

Abroad:

| | Terms | What came | For a frame |
|---|---|---|---|
| Flanders, `miv.opendata.belfla.be/miv/verkeersdata` | [free model license](https://www.vlaanderen.be/datavindplaats/catalogus/meten-in-vlaanderen-minuutwaarden-verkeersmetingen), credit | 5,113 lane detectors, 1 to 2 minutes old, 313 KB zipped, 9.7 MB of XML | 90 MB a day at every 5 minutes; much to read |
| France, `tipi.bison-fute.gouv.fr/.../qtvDir.xml` | [Licence Ouverte 2.0](https://www.data.gouv.fr/datasets/626113a9e7a3010e25422e7f) | 1,342 stations, 31 KB zipped, 1.4 MB of XML, every 6 minutes | good; only highways the state runs, not toll ones. Places in a CSV file, not fetched |
| Finland, `tie.digitraffic.fi/api/tms/v1/stations/data` | [CC BY 4.0](https://www.digitraffic.fi/en/terms-of-service/); 60 a minute; robots.txt allows all | 520 stations, 1 minute old, 145 KB zipped | fine, but stations are far apart |
| Hong Kong, `resource.data.one.gov.hk/td/traffic-detectors/irnAvgSpeed-all.xml` | [free with credit](https://data.gov.hk/en/terms-and-conditions) | 4,539 stretches, 1 minute old, 27 KB zipped | good; needs the city's road file, not fetched |
| Netherlands, [NDW](https://opendata.ndw.nu/) | [CC0](https://docs.ndw.nu/algemeen/data-gebruiksvoorwaarden) | 1.06 MB zipped, **71 MB** of XML, every minute | too heavy for the frame |

### Dead or silent, checked

| | |
|---|---|
| New York City, `linkdata.nyctmc.org/data/LinkSpeedQuery.txt` | no key, 26 KB. The file is written anew all the time, but the newest speeds in it are of **December 18, 2026**, and most are 0. 89 of 153 lines on the map are cut off at 255 characters. Worth a look again: [NYC DOT](https://www.nyc.gov/html/dot/html/about/datafeeds.shtml) wants only a disclaimer shown |
| Chicago Traffic Tracker | last speeds of April 30, 2026; marked as deprecated |
| Florida DOT, real-time speeds on ArcGIS | last changed December 16, 2025 |
| Caltrans CWWP2, travel times | free and no key, but of its four files one is of 2019, one of 2022, one empty. Only Orange County's (18 stretches) is live, and its places are blank. PeMS replaces it |
| Iowa DOT | the server its page links to (`reactorfeeds.org`) refused the connection |

### Ruled out, or needs an owner's decision

| | Why |
|---|---|
| Massachusetts, MassDOT travel times | **couldn't be settled.** mass.gov refuses programs (403), so its page was left alone. An address on `dotfeeds.state.ma.us` that was only a guess gave a 504. Somebody should open [Highway data for developers](https://www.mass.gov/info-details/highway-data-for-developers) in a browser and read the address and the terms |
| Washington State, WSDOT | the traffic flow answers 401 without an access code. [Free](https://www.wsdot.wa.gov/traffic/api/), for an email address |
| 511 systems: Wisconsin, Alaska, Nevada, Louisiana | read on their pages: account and developer key; Nevada grants none at the moment. San Francisco Bay, Georgia, New York, Arizona and others use the same kind of site; not read one by one |
| Houston TranStar | has speeds by stretch, but [live feeds only on request](https://traffic.houstontranstar.org/datafeed/datafeed_info.aspx) |
| Florida, second service (`arcportal.cflsmartroads.com`) | open, but its layers are named after HERE, whose data isn't Florida's to give away |
| Madrid | speeds came, but its robots.txt answers 403: left alone |
| Work zones, [WZDx](https://www.transportation.gov/av/data/wzdx) | work zones, not speeds (read about, not fetched) |
| Colorado, Pennsylvania, Illinois, Michigan, UK, Germany | not settled. National Highways in England gives a key for each account; for the others no keyless source of speeds turned up, which doesn't prove there is none |
| TomTom | [key and account](https://docs.tomtom.com/traffic-api/documentation/tomtom-maps/v1/product-information/introduction). A key in a public repository is everybody's |
| Mapbox | [a license from its sales department](https://docs.mapbox.com/data/traffic/guides/) |
| Google | [no storing, and no use outside its own services](https://developers.google.com/maps/documentation/tile/policies) |
| Waze | [for agencies and road operators](https://support.google.com/waze/partners/answer/10453062) |
| HERE | account and key as far as known; its terms weren't readable |

## 3. Conclusion

**Feasible as an extra for some regions, not as a feature of the whole map.** Live colors would work now in California (Los Angeles, San Francisco Bay, San Diego, Sacramento, Inland Empire, Orange County, Central Valley) and the Twin Cities. Somebody in Boston would see roads without colors.

### Smallest first version

California only, freeways only, with live colors, switched off until somebody turns it on. Minnesota next: same code, another reader. Plain interstates for the rest of the country can come along for 210 KB, if an owner wants lines without colors at all.

| Part | What |
|---|---|
| File | `assets/roads_ca.txt`: the lines, and for each the station numbers with their place along it. Estimated 200 to 300 KB for 10,000 stations; not made yet. A new tool step matches stations to roads (it worked for the picture) |
| Classes | `Roads.java` (file, lines, which piece has which color) and `Traffic.java` (asking, resting, age), about 400 lines, after `City` and `Subway` |
| Hooks | one call in `MapView.draw` before `subway.draw`, the credits line, `Prefs`, one switch: "Highway traffic: color freeways by speed where a state publishes it" |
| Requests | only switched on and while the map shows the state, from zoom 8.5: each district on the screen every 5 minutes plus chance, with `If-Modified-Since`; every 15 at night. Three districts are 36 an hour. Rest after a failure as in `Subway.refused`. The service states no limit |
| Age | older than 30 minutes: back to plain. New York shows why: go by the time **in** the file, not that of the file |
| Memory | under 1 MB, gone 3 minutes after the map left |
| Pages | limits, README (source, terms), testing, and a check with a recorded answer |

**Effort:** the tool and its file, the two classes, tests in the simulator, then memory and speed in the emulator against `main`, then a real frame at rush hour. Small next to Boston's trains: nothing to tap, no cards, no movement.

### Risks

1. **The source goes away.** California's page calls itself temporary. Three of the US feeds looked at here had died quietly. Each state is its own format to look after.
2. **Speed on the frame** isn't measured (see above).
3. **Data use:** up to 100 MB a day for a frame that always shows Los Angeles, since PeMS doesn't zip.
4. **Too much on the map.** Green lines everywhere compete with aircraft, which are the point. Coloring only slow stretches would be calmer.
5. **People may trust it.** It is 10 to 25 minutes old and not for deciding on a route.

### Questions for an owner

1. Is traffic in California and Minnesota worth it when it doesn't come to Boston, or is Boston the point? Then the first step is MassDOT's page, by hand.
2. Plain interstates where there are no speeds: wanted, or only clutter?
3. Colors: green, orange and red, or gray, yellow and pink? Or only slow stretches?
4. Sources that state no terms (Minnesota, Delaware, Maryland): use them, ask first, or leave them?
5. Is a free access code for an email address (Washington State) acceptable? It would be readable in this public repository. The rule today says no.
6. Is 100 MB a day fine for a frame that shows Los Angeles all day?

## Trying the tool

```bash
python tools/make_roads.py out.txt tl_2025_us_primaryroads.zip --kinds I --exact 100
```

It needs only Python, reads files that were downloaded before, and nothing in the app or the build uses it yet. The pictures were drawn with scripts that aren't in the repository.
